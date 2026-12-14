package io.github.quezka.herald

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * clean arch layering on src imports
 * domain -> nothing ; application -> domain ; infra -> application + domain ; presentation -> application + domain
 * root pkg (`HeraldApp`) = composition root -> all
 */
class ArchitectureTest {
    private val base = "io.github.quezka.herald"
    private val root = listOf(File("src/main/java/io/github/quezka/herald"), File("app/src/main/java/io/github/quezka/herald")).first { it.isDirectory }

    private fun layer(name: String) = File(root, name).walkTopDown().filter { it.extension == "kt" }.toList()

    private fun imports(f: File) = f.readLines().map { it.trim() }.filter { it.startsWith("import ") }.map { it.removePrefix("import ").trim() } +
        // fully qualified use inside code
        Regex("""\b(io\.github\.quezka\.herald\.[a-z]+)\.""").findAll(f.readText()).map { it.groupValues[1] + "." }.toList()

    private fun violations(layerName: String, forbidden: List<String>): List<String> = layer(layerName).flatMap { f ->
        imports(f).filter { imp -> forbidden.any { imp.startsWith(it) } }.map { "${f.name}: $it" }
    }

    @Test fun `layers exist`() {
        listOf("domain", "application", "infra", "presentation").forEach { assertTrue("$it missing", layer(it).isNotEmpty()) }
    }

    @Test fun `domain is pure kotlin`() {
        val v = violations("domain", listOf("$base.application", "$base.infra", "$base.presentation", "$base.R", "android.", "androidx.", "com.google."))
        assertTrue(v.joinToString("\n"), v.isEmpty())
    }

    @Test fun `application depends only on domain`() {
        val v = violations("application", listOf("$base.infra", "$base.presentation", "$base.R", "android.", "androidx.", "com.google."))
        assertTrue(v.joinToString("\n"), v.isEmpty())
    }

    @Test fun `infra never uses presentation`() {
        val v = violations("infra", listOf("$base.presentation"))
        assertTrue(v.joinToString("\n"), v.isEmpty())
    }

    @Test fun `presentation never uses infra`() {
        val v = violations("presentation", listOf("$base.infra"))
        assertTrue(v.joinToString("\n"), v.isEmpty())
    }
}
