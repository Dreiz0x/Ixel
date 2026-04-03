package com.ixel.indexer

import com.ixel.contracts.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.slf4j.LoggerFactory
import java.io.File
import java.security.MessageDigest

// ─────────────────────────────────────────────────────────────────────────────
// Checksum utility
// ─────────────────────────────────────────────────────────────────────────────

private fun String.md5(): String {
    val bytes = MessageDigest.getInstance("MD5").digest(toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
}

// ─────────────────────────────────────────────────────────────────────────────
// Kotlin file parser — regex-based, no external deps, fully offline
// ─────────────────────────────────────────────────────────────────────────────

object KotlinFileParser {

    private val log = LoggerFactory.getLogger(KotlinFileParser::class.java)

    // Patterns
    private val PACKAGE_RE = Regex("""^\s*package\s+([\w.]+)""")
    private val IMPORT_RE = Regex("""^\s*import\s+([\w.*]+)(?:\s+as\s+(\w+))?""")
    private val CLASS_RE = Regex(
        """^\s*((?:public|private|protected|internal|abstract|open|sealed|data|enum|annotation|inner)\s+)*""" +
            """(class|interface|object|enum\s+class|sealed\s+class|sealed\s+interface|data\s+class|data\s+object)\s+(\w+)"""
    )
    private val FUN_RE = Regex(
        """^\s*((?:public|private|protected|internal|override|abstract|open|suspend|inline|operator|infix|external|actual|expect)\s+)*""" +
            """fun\s+(?:<[^>]*>\s*)?(?:(\w+)\.)?(\w+)\s*\(([^)]*)\)(?:\s*:\s*([\w<>?,\s.?*]+))?"""
    )
    private val PROP_RE = Regex(
        """^\s*((?:public|private|protected|internal|override|abstract|open|lateinit|const|val|var)\s+)*""" +
            """(val|var)\s+(?:(\w+)\.)?(\w+)\s*(?::\s*([\w<>?,\s.?*]+))?"""
    )
    private val TYPEALIAS_RE = Regex("""^\s*typealias\s+(\w+)\s*=\s*(.+)""")
    private val ANNOTATION_RE = Regex("""^\s*@(\w+)""")

    fun parse(file: File, projectId: ProjectId, fileId: String): ParseResult {
        val lines = file.readLines()
        val content = file.readText()
        val checksum = content.md5()

        var packageName = ""
        val imports = mutableListOf<ImportRecord>()
        val symbols = mutableListOf<SymbolRecord>()

        val pendingAnnotations = mutableListOf<String>()

        lines.forEachIndexed { index, line ->
            val lineNum = index + 1

            // Package
            PACKAGE_RE.find(line)?.let {
                packageName = it.groupValues[1]
                return@forEachIndexed
            }

            // Imports
            IMPORT_RE.find(line)?.let { match ->
                val importedName = match.groupValues[1]
                val alias = match.groupValues[2].takeIf { it.isNotBlank() }
                imports += ImportRecord(
                    id = "$fileId:import:$lineNum",
                    fileId = fileId,
                    projectId = projectId,
                    importedName = importedName,
                    isWildcard = importedName.endsWith("*"),
                    isAlias = alias != null,
                    alias = alias,
                    line = lineNum
                )
                return@forEachIndexed
            }

            // Collect annotations for next symbol
            ANNOTATION_RE.find(line)?.let {
                pendingAnnotations += it.groupValues[1]
                return@forEachIndexed
            }

            // Type alias
            TYPEALIAS_RE.find(line)?.let { match ->
                val name = match.groupValues[1]
                symbols += SymbolRecord(
                    id = "$fileId:typealias:$name:$lineNum",
                    projectId = projectId,
                    fileId = fileId,
                    qualifiedName = "$packageName.$name",
                    simpleName = name,
                    kind = SymbolKind.TYPEALIAS,
                    visibility = Visibility.PUBLIC,
                    startLine = lineNum,
                    endLine = lineNum,
                    annotations = pendingAnnotations.toList()
                )
                pendingAnnotations.clear()
                return@forEachIndexed
            }

            // Classes / interfaces / objects
            CLASS_RE.find(line)?.let { match ->
                val modifiers = match.groupValues[1].trim()
                val keyword = match.groupValues[2].trim()
                val name = match.groupValues[3]

                val kind = when {
                    keyword.contains("data class") || keyword.contains("data object") -> SymbolKind.DATA_CLASS
                    keyword.contains("sealed") -> SymbolKind.SEALED_CLASS
                    keyword.contains("enum") -> SymbolKind.ENUM_CLASS
                    keyword == "interface" -> SymbolKind.INTERFACE
                    keyword == "object" -> SymbolKind.OBJECT
                    else -> SymbolKind.CLASS
                }

                val visibility = when {
                    modifiers.contains("private") -> Visibility.PRIVATE
                    modifiers.contains("protected") -> Visibility.PROTECTED
                    modifiers.contains("internal") -> Visibility.INTERNAL
                    else -> Visibility.PUBLIC
                }

                symbols += SymbolRecord(
                    id = "$fileId:${kind.name.lowercase()}:$name:$lineNum",
                    projectId = projectId,
                    fileId = fileId,
                    qualifiedName = "$packageName.$name",
                    simpleName = name,
                    kind = kind,
                    visibility = visibility,
                    startLine = lineNum,
                    endLine = lineNum,
                    isAbstract = modifiers.contains("abstract"),
                    annotations = pendingAnnotations.toList()
                )
                pendingAnnotations.clear()
                return@forEachIndexed
            }

            // Functions
            FUN_RE.find(line)?.let { match ->
                val modifiers = match.groupValues[1].trim()
                val receiver = match.groupValues[4].takeIf { it.isNotBlank() }
                val name = match.groupValues[5]
                val params = match.groupValues[6]
                val returnType = match.groupValues[7].takeIf { it.isNotBlank() }

                val visibility = when {
                    modifiers.contains("private") -> Visibility.PRIVATE
                    modifiers.contains("protected") -> Visibility.PROTECTED
                    modifiers.contains("internal") -> Visibility.INTERNAL
                    else -> Visibility.PUBLIC
                }

                val qualName = if (receiver != null) "$packageName.$receiver.$name" else "$packageName.$name"
                val signature = buildString {
                    if (receiver != null) append("$receiver.")
                    append("$name($params)")
                    if (returnType != null) append(": $returnType")
                }

                val kind = if (receiver != null) SymbolKind.EXTENSION_FUNCTION else SymbolKind.FUNCTION

                symbols += SymbolRecord(
                    id = "$fileId:fun:$name:$lineNum",
                    projectId = projectId,
                    fileId = fileId,
                    qualifiedName = qualName,
                    simpleName = name,
                    kind = kind,
                    visibility = visibility,
                    startLine = lineNum,
                    endLine = lineNum,
                    signature = signature,
                    isAbstract = modifiers.contains("abstract"),
                    isOverride = modifiers.contains("override"),
                    annotations = pendingAnnotations.toList()
                )
                pendingAnnotations.clear()
                return@forEachIndexed
            }

            // Properties
            PROP_RE.find(line)?.let { match ->
                val modifiers = match.groupValues[1].trim()
                val keyword = match.groupValues[2]
                val receiver = match.groupValues[3].takeIf { it.isNotBlank() }
                val name = match.groupValues[4]

                if (name.isBlank() || name == "val" || name == "var") return@let

                val visibility = when {
                    modifiers.contains("private") -> Visibility.PRIVATE
                    modifiers.contains("protected") -> Visibility.PROTECTED
                    modifiers.contains("internal") -> Visibility.INTERNAL
                    else -> Visibility.PUBLIC
                }

                val kind = if (receiver != null) SymbolKind.EXTENSION_PROPERTY else SymbolKind.PROPERTY
                val qualName = if (receiver != null) "$packageName.$receiver.$name" else "$packageName.$name"

                symbols += SymbolRecord(
                    id = "$fileId:prop:$name:$lineNum",
                    projectId = projectId,
                    fileId = fileId,
                    qualifiedName = qualName,
                    simpleName = name,
                    kind = kind,
                    visibility = visibility,
                    startLine = lineNum,
                    endLine = lineNum,
                    isOverride = modifiers.contains("override"),
                    annotations = pendingAnnotations.toList()
                )
                pendingAnnotations.clear()
                return@forEachIndexed
            }

            // Clear annotations if nothing matched
            if (line.isNotBlank() && !line.trimStart().startsWith("@")) {
                pendingAnnotations.clear()
            }
        }

        return ParseResult(
            packageName = packageName,
            imports = imports,
            symbols = symbols,
            checksum = checksum,
            lineCount = lines.size
        )
    }
}

data class ParseResult(
    val packageName: String,
    val imports: List<ImportRecord>,
    val symbols: List<SymbolRecord>,
    val checksum: String,
    val lineCount: Int
)

// ─────────────────────────────────────────────────────────────────────────────
// Indexer engine — walks a repo and emits IndexEvents
// ─────────────────────────────────────────────────────────────────────────────

class IndexerEngine {

    private val log = LoggerFactory.getLogger(IndexerEngine::class.java)

    fun indexProject(
        projectId: ProjectId,
        rootDir: File,
        trigger: SnapshotTrigger = SnapshotTrigger.FULL_INDEX,
        changedFiles: List<File>? = null
    ): Flow<IndexEvent> = flow {
        val snapshotId = "snap-${System.currentTimeMillis()}"
        val startTime = System.currentTimeMillis()

        log.info("Starting index for project=$projectId root=${rootDir.absolutePath} trigger=$trigger")

        val filesToIndex = if (changedFiles != null && trigger == SnapshotTrigger.INCREMENTAL) {
            changedFiles.filter { it.extension == "kt" }
        } else {
            rootDir.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .toList()
        }

        log.info("Found ${filesToIndex.size} Kotlin files to index")

        filesToIndex.forEach { file ->
            try {
                val fileId = "${projectId}:${file.relativeTo(rootDir).path.replace(File.separatorChar, ':')}"
                val result = KotlinFileParser.parse(file, projectId, fileId)

                val fileRecord = FileRecord(
                    id = fileId,
                    projectId = projectId,
                    absolutePath = file.absolutePath,
                    relativePath = file.relativeTo(rootDir).path,
                    packageName = result.packageName,
                    lastModified = file.lastModified(),
                    checksum = result.checksum,
                    lineCount = result.lineCount
                )

                emit(IndexEvent.FileIndexed(projectId, System.currentTimeMillis(), fileRecord))

                result.imports.forEach { import ->
                    emit(IndexEvent.ImportFound(projectId, System.currentTimeMillis(), import))
                }

                result.symbols.forEach { symbol ->
                    emit(IndexEvent.SymbolIndexed(projectId, System.currentTimeMillis(), symbol))
                }
            } catch (e: Exception) {
                log.error("Failed to parse file=${file.absolutePath}", e)
            }
        }

        val duration = System.currentTimeMillis() - startTime
        log.info("Index completed project=$projectId duration=${duration}ms snapshot=$snapshotId")

        emit(IndexEvent.IndexCompleted(projectId, System.currentTimeMillis(), snapshotId, trigger))
    }
}
