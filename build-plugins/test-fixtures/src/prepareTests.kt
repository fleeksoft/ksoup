package com.fleeksoft.ksoup.build

import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.nio.file.Path
import java.util.zip.GZIPInputStream

/** Each backend runs the same tests in isolation because their parseFile extensions overlap. */
@TaskAction
fun prepareTests(
    moduleName: String,
    @Input sources: Path,
    @Input jvmSources: Path,
    @Input resources: Path,
    @Output commonOutput: Path,
    @Output jvmOutput: Path,
    @Output fixtures: Path,
) {
    for (output in listOf(commonOutput, jvmOutput, fixtures)) {
        output.toFile().apply {
            deleteRecursively()
            mkdirs()
        }
    }
    val isCore = moduleName == "ksoup-test"
    if (!isCore) {
        sources.toFile().copyRecursively(commonOutput.toFile(), overwrite = true)
        jvmSources.toFile().copyRecursively(jvmOutput.toFile(), overwrite = true)
    }

    val root = resources.toFile()
    root.walkTopDown().filter { it.isFile && it.extension in setOf("gz", "z") }.forEach { compressed ->
        val target = fixtures.resolve(compressed.relativeTo(root).path).toFile()
        target.parentFile.mkdirs()
        GZIPInputStream(compressed.inputStream()).use { input ->
            target.outputStream().use { input.copyTo(it) }
        }
    }

    commonOutput.resolve("BuildConfig.kt").toFile().writeText(
        """
        package com.fleeksoft.ksoup

        internal object BuildConfig {
            const val RESOURCES = "${root.invariantSeparatorsPath}"
            const val UNPACKED_RESOURCES = "${fixtures.toFile().invariantSeparatorsPath}"
            const val isGithubActions = ${System.getenv("GITHUB_ACTIONS").toBoolean()}
            const val isCore = $isCore
        }
        """.trimIndent()
    )
}
