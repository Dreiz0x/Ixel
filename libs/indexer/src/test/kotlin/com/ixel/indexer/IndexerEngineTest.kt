package com.ixel.indexer

import com.ixel.contracts.*
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class IndexerEngineTest {

    @TempDir
    lateinit var tempDir: File

    private val engine = IndexerEngine()

    @Test
    fun `indexes a single kotlin file and emits events`() = runTest {
        val kt = File(tempDir, "MyClass.kt")
        kt.writeText(
            """
            package com.demo

            class MyClass {
                fun doSomething(): String = "hello"
                val name: String = "world"
            }
            """.trimIndent()
        )

        val events = engine.indexProject("proj-1", tempDir).toList()

        val fileIndexed = events.filterIsInstance<IndexEvent.FileIndexed>()
        val symbolIndexed = events.filterIsInstance<IndexEvent.SymbolIndexed>()
        val completed = events.filterIsInstance<IndexEvent.IndexCompleted>()

        fileIndexed.shouldNotBeEmpty()
        symbolIndexed.shouldNotBeEmpty()
        completed.size shouldBe 1

        val symbols = symbolIndexed.map { it.symbol }
        symbols.any { it.simpleName == "MyClass" && it.kind == SymbolKind.CLASS } shouldBe true
        symbols.any { it.simpleName == "doSomething" && it.kind == SymbolKind.FUNCTION } shouldBe true
        symbols.any { it.simpleName == "name" && it.kind == SymbolKind.PROPERTY } shouldBe true
    }

    @Test
    fun `detects package name correctly`() = runTest {
        val kt = File(tempDir, "Foo.kt")
        kt.writeText(
            """
            package com.ixel.test

            class Foo
            """.trimIndent()
        )

        val events = engine.indexProject("proj-2", tempDir).toList()
        val fileEvent = events.filterIsInstance<IndexEvent.FileIndexed>().first()
        fileEvent.file.packageName shouldBe "com.ixel.test"
    }

    @Test
    fun `detects imports correctly`() = runTest {
        val kt = File(tempDir, "Bar.kt")
        kt.writeText(
            """
            package com.demo

            import android.content.Context
            import kotlinx.coroutines.flow.Flow

            class Bar
            """.trimIndent()
        )

        val events = engine.indexProject("proj-3", tempDir).toList()
        val imports = events.filterIsInstance<IndexEvent.ImportFound>().map { it.import }

        imports.any { it.importedName == "android.content.Context" } shouldBe true
        imports.any { it.importedName == "kotlinx.coroutines.flow.Flow" } shouldBe true
    }

    @Test
    fun `detects data class`() = runTest {
        val kt = File(tempDir, "User.kt")
        kt.writeText(
            """
            package com.demo

            data class User(val id: String, val name: String)
            """.trimIndent()
        )

        val events = engine.indexProject("proj-4", tempDir).toList()
        val symbols = events.filterIsInstance<IndexEvent.SymbolIndexed>().map { it.symbol }
        symbols.any { it.simpleName == "User" && it.kind == SymbolKind.DATA_CLASS } shouldBe true
    }

    @Test
    fun `detects interface`() = runTest {
        val kt = File(tempDir, "Repo.kt")
        kt.writeText(
            """
            package com.demo

            interface Repository {
                fun findAll(): List<String>
            }
            """.trimIndent()
        )

        val events = engine.indexProject("proj-5", tempDir).toList()
        val symbols = events.filterIsInstance<IndexEvent.SymbolIndexed>().map { it.symbol }
        symbols.any { it.simpleName == "Repository" && it.kind == SymbolKind.INTERFACE } shouldBe true
    }

    @Test
    fun `ignores non-kotlin files`() = runTest {
        File(tempDir, "readme.md").writeText("# Hello")
        File(tempDir, "config.json").writeText("{}")
        File(tempDir, "Main.kt").writeText("package com.demo\nfun main() {}")

        val events = engine.indexProject("proj-6", tempDir).toList()
        val files = events.filterIsInstance<IndexEvent.FileIndexed>()
        files.size shouldBe 1
        files.first().file.relativePath shouldBe "Main.kt"
    }

    @Test
    fun `parser produces valid checksum`() = runTest {
        val kt = File(tempDir, "Check.kt")
        kt.writeText("package com.demo\nclass Check")

        val events = engine.indexProject("proj-7", tempDir).toList()
        val file = events.filterIsInstance<IndexEvent.FileIndexed>().first().file
        file.checksum shouldNotBe ""
        file.checksum.length shouldBe 32
    }
}
