package com.ixel.explain

import com.ixel.contracts.DiffRecord
import com.ixel.contracts.IssueRecord
import kotlinx.serialization.Serializable

// ─────────────────────────────────────────────────────────────────────────────
// Contracts
// ─────────────────────────────────────────────────────────────────────────────

@Serializable
data class ExplainContext(
    val projectName: String,
    val language: String = "Kotlin",
    val additionalContext: String? = null
)

@Serializable
data class Explanation(
    val issueId: String,
    val humanReadable: String,
    val whyItMatters: String,
    val suggestedSteps: List<String>,
    val generatedByAi: Boolean = false
)

@Serializable
data class Summary(
    val diffId: String,
    val headline: String,
    val impact: String,
    val changesDescription: String,
    val generatedByAi: Boolean = false
)

// ─────────────────────────────────────────────────────────────────────────────
// Interface — IA is optional, never the foundation
// ─────────────────────────────────────────────────────────────────────────────

interface ExplainProvider {
    suspend fun explainIssue(issue: IssueRecord, context: ExplainContext): Explanation
    suspend fun summarizeDiff(diff: DiffRecord, context: ExplainContext): Summary
}

// ─────────────────────────────────────────────────────────────────────────────
// NoopExplainProvider — system works without AI
// ─────────────────────────────────────────────────────────────────────────────

class NoopExplainProvider : ExplainProvider {

    override suspend fun explainIssue(issue: IssueRecord, context: ExplainContext): Explanation {
        return Explanation(
            issueId = issue.id,
            humanReadable = issue.evidence,
            whyItMatters = defaultWhyItMatters(issue),
            suggestedSteps = listOf(issue.suggestedAction),
            generatedByAi = false
        )
    }

    override suspend fun summarizeDiff(diff: DiffRecord, context: ExplainContext): Summary {
        val added = diff.entries.count { it.type.name.contains("ADDED") }
        val removed = diff.entries.count { it.type.name.contains("REMOVED") }
        val modified = diff.entries.count { it.type.name.contains("MODIFIED") || it.type.name.contains("CHANGED") }

        return Summary(
            diffId = diff.id,
            headline = "Snapshot diff: +$added added, -$removed removed, ~$modified modified",
            impact = if (modified > 0) "Signature changes may require caller updates" else "Structural changes only",
            changesDescription = diff.entries.joinToString("\n") { "[${it.type.name}] ${it.symbolName} — ${it.detail}" },
            generatedByAi = false
        )
    }

    private fun defaultWhyItMatters(issue: IssueRecord): String = when (issue.kind) {
        com.ixel.contracts.IssueKind.DECLARED_UNUSED ->
            "Dead code increases maintenance burden and can confuse future developers"
        com.ixel.contracts.IssueKind.UNRESOLVED_REFERENCE ->
            "Unresolved references will cause compilation errors or runtime crashes"
        com.ixel.contracts.IssueKind.API_SIGNATURE_CHANGED ->
            "Changed signatures break existing callers silently if not updated"
        com.ixel.contracts.IssueKind.CYCLIC_DEPENDENCY ->
            "Cyclic dependencies make the codebase fragile and hard to test in isolation"
        com.ixel.contracts.IssueKind.ORPHAN_FILE ->
            "Files with no symbols may be leftovers that add noise to the project"
        com.ixel.contracts.IssueKind.MISSING_IMPORT_CANDIDATE ->
            "Missing imports suggest a symbol is used without being properly brought into scope"
    }
}
