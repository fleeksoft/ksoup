import java.util.zip.GZIPInputStream
import org.gradle.api.tasks.testing.AbstractTestTask

val isGithubActions: Boolean = System.getenv("GITHUB_ACTIONS")?.toBoolean() == true
val libBuildType = project.findProperty("libBuildType")?.toString() ?: "core"
val unpackedResources = layout.buildDirectory.dir("unpackedTestResources")

// Unpack once with the build JDK so all targets can read the same fixtures.
val unpackGzipFixtures by tasks.registering {
    val resources = layout.projectDirectory.dir("testResources").asFile
    val compressed = fileTree(resources) { include("**/*.gz", "**/*.z") }
    inputs.files(compressed).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(unpackedResources)

    doLast {
        compressed.forEach { file ->
            val target = unpackedResources.get().asFile.resolve(file.relativeTo(resources))
            target.parentFile.mkdirs()
            GZIPInputStream(file.inputStream()).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }
}

tasks.withType<AbstractTestTask>().configureEach {
    inputs.files(unpackGzipFixtures)
}

kotlin {
    sourceSets {
        commonTest {
            dependencies {
                when (libBuildType) {
                    "kotlinx" -> {
//                        implementation("com.fleeksoft.ksoup:ksoup-kotlinx:${libs.versions.libraryVersion.get()}")
                        implementation(project(":ksoup-kotlinx"))
                    }

                    "okio" -> {
//                        implementation("com.fleeksoft.ksoup:ksoup-okio:${libs.versions.libraryVersion.get()}")
                        implementation(project(":ksoup-okio"))
                    }

                    else -> {
                        implementation(project(":ksoup-io-fake"))
                    }
                }
            }
        }
    }
}

val generateBuildConfigFile by tasks.registering {
    group = "build setup"
    val outputDir = layout.buildDirectory.dir("generated/kotlin/$libBuildType")
    inputs.property("libBuildType", libBuildType)
    inputs.property("isGithubActions", isGithubActions)
    outputs.dir(outputDir)

    doLast {
        val content =
            """
            package com.fleeksoft.ksoup

            object BuildConfig {
                const val PROJECT_ROOT: String = "${rootProject.rootDir.absolutePath.replace("\\", "\\\\")}"
                const val UNPACKED_RESOURCES: String = "${unpackedResources.get().asFile.invariantSeparatorsPath}"
                const val isGithubActions: Boolean = $isGithubActions
                const val libBuildType: String = "$libBuildType"
                const val isKotlinx: Boolean = ${libBuildType == "kotlinx" || libBuildType == "common"}
                const val isOkio: Boolean = ${libBuildType == "okio"}
                const val isCore: Boolean = ${libBuildType == "core"}
            }
            """.trimIndent()
        outputDir.get().file("BuildConfig.kt").asFile.writeText(content)
    }
}

kotlin.sourceSets.commonTest {
    kotlin.srcDir(generateBuildConfigFile)
}
