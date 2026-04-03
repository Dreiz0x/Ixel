package com.ixel.rules

import com.ixel.contracts.*
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.util.UUID

class RulesEngineTest {

    private fun makeSymbol(
        name: String,
        kind: SymbolKind = SymbolKind.FUNCTION,
        visibility: Visibility = Visibility.PUBLIC,
        fileId: String = "file-1",
        projectId: String = "proj-1",
        signature: String? = null
    ) = SymbolRecord(
        id = UUID.randomUUID().toString(),
        projectId = projectId,
        fileId = fileId,
        qualifiedName = "com.demo.$name",
        simpleName = name,
        kind = kind,
        visibility = visibility,
        startLine = 1,
        endLine = 10,
        signature = signature
    )

    private fun makeFile(id: String = "file-1", projectId: String = "proj-1") = FileRecord(
        id = id,
        projectId = projectId,
        absolutePath = "/project/$id.kt",
        relativePath = "$id.kt",
        packageName = "com.demo",
        lastModified = System.currentTimeMillis(),
        checksum = "abc123",
        lineCount = 50
    )

    @Test
    fun `DECLARED_UNUSED detects unreferenced public function`() {
        val symbol = makeSymbol("unusedFun")
        val context = AuditContext(
            projectId = "proj-1",
            snapshotId = "snap-1",
            symbols = listOf(symbol),
            relations = emptyList(),
            files = listOf(makeFile())
        )

        val issues = DeclaredUnusedRule().evaluate(context)
        issues.shouldNotBeEmpty()
        issues.first().kind shouldBe IssueKind.DECLARED_UNUSED
        issues.first().symbolName shouldBe "unusedFun"
    }

    @Test
    fun `DECLARED_UNUSED ignores referenced symbols`() {
        val symbol = makeSymbol("usedFun")
        val relation = RelationRecord(
            id = UUID.randomUUID().toString(),
            projectId = "proj-1",
            fromSymbolId = "other-sym",
            toSymbolId = symbol.id,
            type = RelationType.CALLS,
            snapshotId = "snap-1"
        )
        val context = AuditContext(
            projectId = "proj-1",
            snapshotId = "snap-1",
            symbols = listOf(symbol),
            relations = listOf(relation),
            files = listOf(makeFile())
        )

        val issues = DeclaredUnusedRule().evaluate(context)
        issues.none { it.symbolName == "usedFun" } shouldBe true
    }

    @Test
    fun `DECLARED_UNUSED ignores private symbols`() {
        val symbol = makeSymbol("privateFun", visibility = Visibility.PRIVATE)
        val context = AuditContext(
            projectId = "proj-1",
            snapshotId = "snap-1",
            symbols = listOf(symbol),
            relations = emptyList(),
            files = listOf(makeFile())
        )

        val issues = DeclaredUnusedRule().evaluate(context)
        issues.none { it.symbolName == "privateFun" } shouldBe true
    }

    @Test
    fun `UNRESOLVED_REFERENCE detects missing symbol`() {
        val fromSymbol = makeSymbol("caller")
        val relation = RelationRecord(
            id = UUID.randomUUID().toString(),
            projectId = "proj-1",
            fromSymbolId = fromSymbol.id,
            toSymbolId = "com.demo.MissingClass",
            type = RelationType.USES_TYPE,
            snapshotId = "snap-1"
        )
        val context = AuditContext(
            projectId = "proj-1",
            snapshotId = "snap-1",
            symbols = listOf(fromSymbol),
            relations = listOf(relation),
            files = listOf(makeFile())
        )

        val issues = UnresolvedReferenceRule().evaluate(context)
        issues.shouldNotBeEmpty()
        issues.first().kind shouldBe IssueKind.UNRESOLVED_REFERENCE
    }

    @Test
    fun `UNRESOLVED_REFERENCE ignores kotlin stdlib references`() {
        val fromSymbol = makeSymbol("caller")
        val relation = RelationRecord(
            id = UUID.randomUUID().toString(),
            projectId = "proj-1",
            fromSymbolId = fromSymbol.id,
            toSymbolId = "kotlin.String",
            type = RelationType.USES_TYPE,
            snapshotId = "snap-1"
        )
        val context = AuditContext(
            projectId = "proj-1",
            snapshotId = "snap-1",
            symbols = listOf(fromSymbol),
            relations = listOf(relation),
            files = listOf(makeFile())
        )

        val issues = UnresolvedReferenceRule().evaluate(context)
        issues.none { it.kind == IssueKind.UNRESOLVED_REFERENCE } shouldBe true
    }

    @Test
    fun `API_SIGNATURE_CHANGED detects changed function signature`() {
        val current = makeSymbol("doSomething", signature = "doSomething(query: String, filter: FilterParams?): Flow<List<Doc>>")
        val previous = makeSymbol("doSomething", signature = "doSomething(query: String): List<Doc>")
            .copy(id = current.id, qualifiedName = current.qualifiedName)

        val context = AuditContext(
            projectId = "proj-1",
            snapshotId = "snap-2",
            symbols = listOf(current),
            relations = emptyList(),
            files = listOf(makeFile()),
            previousSymbols = listOf(previous)
        )

        val issues = ApiSignatureChangedRule().evaluate(context)
        issues.shouldNotBeEmpty()
        issues.first().kind shouldBe IssueKind.API_SIGNATURE_CHANGED
    }

    @Test
    fun `ORPHAN_FILE detects file with no symbols`() {
        val file = makeFile("empty-file")
        val context = AuditContext(
            projectId = "proj-1",
            snapshotId = "snap-1",
            symbols = emptyList(),
            relations = emptyList(),
            files = listOf(file)
        )

        val issues = OrphanFileRule().evaluate(context)
        issues.shouldNotBeEmpty()
        issues.first().kind shouldBe IssueKind.ORPHAN_FILE
    }
}
