import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet
import java.nio.file.Paths
import kotlin.io.path.pathString
import kotlin.jvm.optionals.getOrNull

plugins {
    alias(libs.plugins.kmp)
    alias(libs.plugins.androidLibrary)
}

val libFinder = versionCatalogs.find("libs").get()
var REAL_VERSION = libs.versions.libraryVersion.get()
val JVM_TARGET = JvmTarget.JVM_17
val JDK_VERSION = JavaVersion.VERSION_17

val GROUP = "com.fleeksoft"

kotlin {
    jvm()
    androidTarget()
}

allprojects {
    repositories {
        mavenCentral()
        google()
        gradlePluginPortal()
        mavenLocal()
    }
    version = REAL_VERSION
    group = GROUP

    val isAmperModule = project.file("module.yaml").exists()
    if (project == rootProject || isAmperModule) {
        project.apply(plugin = "kotlin-multiplatform")
        project.apply(plugin = "android-library")

        java.toolchain.languageVersion = JavaLanguageVersion.of(JDK_VERSION.majorVersion)
        kotlin.jvmToolchain(JDK_VERSION.majorVersion.toInt())

        android {
            compileOptions {
                sourceCompatibility = JDK_VERSION
                targetCompatibility = JDK_VERSION
            }
            compileSdk = 36
            namespace = "com.fleeksoft.${project.name.replace("-", ".")}"
            defaultConfig {
                minSdk = 21
            }
        }
        if (isAmperModule) {
            MicroAmper(this).configure()
        }

        // Workaround for AGP Lint requiring a build file in every project it's applied to
        if (project != rootProject && !project.buildFile.exists()) {
            project.projectDir.resolve("build.gradle").writeText("// Dummy build file for AGP Lint compatibility\n")
        }
    }
}

subprojects {
    if (!project.file("module.yaml").exists()) return@subprojects
    apply(plugin = "kotlin-multiplatform")

    kotlin {
        androidTarget {
            this.compilerOptions.jvmTarget.set(JVM_TARGET)
            publishLibraryVariants()
        }
    }

    tasks.withType(org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask::class) {
        compilerOptions.suppressWarnings.set(true)
        // @TODO: We should actually, convert warnings to errors and start removing warnings
        compilerOptions.freeCompilerArgs.add("-nowarn")
    }

    tasks.withType(org.jetbrains.kotlin.gradle.tasks.KotlinNativeLink::class) {

        val folder = this.outputs.files.toList().firstOrNull()
        val fromFolder = File(project.projectDir, "testresources")

        if (folder != null) {
            val copyAfterLink = tasks.create("${this.name}CopyResources", Copy::class)
            copyAfterLink.from(fromFolder)
            copyAfterLink.into(folder)
            this.dependsOn(copyAfterLink)
        }
    }
}

// Tiny, coupled and limited variant of amper compatible with the current structure, so we can bump to Kotlin 2.0.0 in the meantime, while amper is discarded or evolved.
class MicroAmper(val project: Project) {
    private var kotlinPlatforms = mutableListOf<String>()
    private var kotlinAliases = LinkedHashMap<String, List<String>>()
    private var deps = mutableListOf<Dep>()
    private var repos = mutableListOf<String>()

    //val kotlinBasePlatforms by lazy { kotlinPlatforms.groupBy { getKotlinBasePlatform(it) }.filter { it.value != listOf(it.key) } }
    val kotlinBasePlatforms by lazy { kotlinPlatforms.groupBy { getKotlinBasePlatform(it) } }

    fun getKotlinBasePlatform(platform: String): String =
        platform.removeSuffix("X64").removeSuffix("X86").removeSuffix("Arm64").removeSuffix("Arm32")
            .removeSuffix("Simulator").removeSuffix("Device")
            .also {
                check(it.all { !it.isDigit() })
            }

    data class Dep(
        val path: String,
        val exported: Boolean,
        val test: Boolean,
        val platform: String,
        val compileOnly: Boolean
    ) {
        val rplatform = platform.takeIf { it.isNotEmpty() } ?: "common"
        val configuration =
            "${if (rplatform == "android" && test) "androidUnitTest" else "$rplatform${if (test) "Test" else "Main"}"}${if (exported && !test) "Api" else if (compileOnly) "CompileOnly" else "Implementation"}"
    }

    fun parseFile(file: File, lines: List<String> = file.readLines()) {
        var mode = ""

        for (line in lines) {
            val tline = line.substringBeforeLast('#').trim().takeIf { it.isNotEmpty() } ?: continue

            if (line.startsWith(" ") || line.startsWith("\t") || line.startsWith("-")) {
                when {
                    mode == "product" -> {
                        //println("product=$tline")
                        when {
                            tline.startsWith("platforms:") -> {
                                val platforms =
                                    tline.substringAfter('[').substringBeforeLast(']').split(',').map { it.trim() }
                                kotlinPlatforms.addAll(platforms)
                            }
                        }
                    }

                    mode == "aliases" -> {
                        //println("aliases=$tline")
                        if (tline.startsWith("-")) {
                            val (alias2, platforms2) = tline.split(":", limit = 2)
                            val alias = alias2.trim('-', ' ')
                            val platforms = platforms2.trim('[', ']', ' ').split(',').map { it.trim() }
                            //println(" -> alias=$alias, platforms=$platforms")
                            kotlinAliases[alias] = platforms
                        }
                    }

                    mode == "repositories" -> {
                        if (tline.startsWith("-")) {
                            repos.add(tline.removePrefix("-").trim())
                        }
                    }

                    mode.contains("dependencies") -> {
                        val platform = mode.substringAfterLast('@', "")
                        val test = mode.startsWith("test")
                        val compileOnly = line.contains(Regex(":\\s*compile-only"))
                        val exported = line.contains(Regex(":\\s*exported"))
                        val path = tline.removePrefix("-").removeSuffix(": exported").removeSuffix(":exported")
                            .removeSuffix(": compile-only")
                            .removeSuffix(":compile-only").trim()
                        if (platform.isBlank() || kotlinBasePlatforms.contains(platform) || kotlinAliases.contains(
                                platform
                            ) || platform == "apple"
                        ) {
                            deps += Dep(
                                path = if (path.contains("/")) replaceLeadingDotsWithFolders(
                                    path,
                                    file.parentFile.absolutePath
                                ) else path,
                                exported = exported,
                                test = test,
                                platform = platform,
                                compileOnly = compileOnly
                            )
                        } else {
                            println("platform not included: $platform in $project")
                        }
                    }
                }
            } else {
                if (tline.endsWith(":")) {
                    mode = tline.trimEnd(':').trim()
                }
                if (tline.startsWith("apply:")) {
                    val paths = tline.substringAfter(':').trim('[', ',', ' ', ']').split(",")
                    for (path in paths) {
                        parseFile(file.parentFile.resolve(path))
                    }
                }
            }
        }
    }

    fun replaceLeadingDotsWithFolders(relativePath: String, basePath: String): String {
        // Normalize and convert both paths to absolute
        val base = Paths.get(basePath).normalize()
        val resolvedRelative = base.resolve(relativePath).normalize()
//        println("base: $basePath")
//        println("resolvedRelative: $resolvedRelative")
//        println("resolvedRelative2: ${resolvedRelative.relativeTo(Paths.get(relativePath))}")
        val totalCounts = relativePath
            .split('/', '\\')
            .count { it == ".." }
        return if (totalCounts > 0) {
            resolvedRelative.pathString.substringAfter(rootDir.absolutePath)
        } else {
            relativePath
        }
    }

    data class SourceSetPair(val main: KotlinSourceSet, val test: KotlinSourceSet) {
        fun dependsOn(other: SourceSetPair) {
            main.dependsOn(other.main)
            test.dependsOn(other.test)
        }
    }

    val sourceSetPairs = LinkedHashMap<String, SourceSetPair>()

    // specific depends on more generic
    fun NamedDomainObjectContainer<KotlinSourceSet>.ssDependsOn(base: String, other: String) {
        if (base == other) return
        //println("$base dependsOn $other")
        ssPair(base).dependsOn(ssPair(other))
    }

    val projectFiles: Set<String> = (project.projectDir.list() ?: emptyArray()).toSet()

    fun SourceDirectorySet.srcDirIfExists(path: String) {
        //if (path in projectFiles) setSrcDirs(listOf(path)) //else println("file doesn't exist $path")
        //srcDir(path)
        setSrcDirs(listOf(path))
    }

    fun NamedDomainObjectContainer<KotlinSourceSet>.ssPair(name: String): SourceSetPair {
        return sourceSetPairs.getOrPut(name) {
            val atName = if (name == "common") "" else "@$name"
            SourceSetPair(
                main = maybeCreate("${name}Main").also {
                    it.kotlin.srcDirIfExists("src$atName")
                    it.resources.srcDirIfExists("resources$atName")
                    it.kotlin.srcDir("build/generated/ksp/$name/${name}Main/kotlin")
                },
                test = maybeCreate(if (name == "android") "androidUnitTest" else "${name}Test").also {
                    it.kotlin.srcDirIfExists("test$atName")
                    it.resources.srcDirIfExists("testResources$atName")
                    it.kotlin.srcDir("build/generated/ksp/$name/${name}Test/kotlin")
                    if (name == "common") {
                        it.dependencies {
                            implementation(kotlin("test"))
                        }
                    }
                }
            )
        }
    }

    fun applyTo() = with(project) {
        if (repos.isNotEmpty()) {
            repositories {
                for (repo in repos) {
                    if (repo == "mavenLocal") {
                        mavenLocal()
                    } else if (repo.startsWith("http")) {
                        maven(repo)
                    }
                }
            }
        }

        val needed = mutableSetOf("common")
        for (platform in kotlinPlatforms) {
            needed.add(platform)
            val basePlatform = getKotlinBasePlatform(platform)
            needed.add(basePlatform)

            val isMacos = platform.startsWith("macos")
            val isIos = platform.startsWith("ios")
            val isTvos = platform.startsWith("tvos")
            val isWatchos = platform.startsWith("watchos")
            val isNative = platform.contains("X86") || platform.contains("X64") || platform.contains("Arm")
            val isApple = isMacos || isIos || isTvos || isWatchos
            val isLinux = platform.startsWith("linux")
            val isPosix = isLinux || isApple

            if (isNative) needed.add("native")
            if (isPosix) needed.add("posix")
            if (isApple) needed.add("apple")
            if (isApple && !isWatchos) needed.add("appleNonWatchos")
            if (isIos || isTvos) needed.add("appleIosTvos")
            if (platform != "jvm" && platform != "android") needed.add("nonJvm")
        }
        for ((alias, platforms) in (kotlinAliases + kotlinBasePlatforms)) {
            if (platforms.any { it in needed }) {
                needed.add(alias)
            }
        }

        project.kotlin.sourceSets {
            if ("nonJvm" in needed) ssDependsOn("nonJvm", "common")
            if ("native" in needed && "nonJvm" in needed) ssDependsOn("native", "nonJvm")
            if ("posix" in needed) ssDependsOn("posix", "native")
            if ("apple" in needed) ssDependsOn("apple", "posix")
            if ("appleNonWatchos" in needed) ssDependsOn("appleNonWatchos", "apple")
            if ("appleIosTvos" in needed) ssDependsOn("appleIosTvos", "apple")

            maybeCreate("commonMain").kotlin.srcDir("build/generated/ksp/metadata/commonMain/kotlin")

            for (platform in kotlinPlatforms) {
                val isMacos = platform.startsWith("macos")
                val isIos = platform.startsWith("ios")
                val isTvos = platform.startsWith("tvos")
                val isWatchos = platform.startsWith("watchos")
                val isNative = platform.contains("X86") || platform.contains("X64") || platform.contains("Arm")
                val isApple = isMacos || isIos || isTvos || isWatchos
                val isLinux = platform.startsWith("linux")
                val isWindows = platform.startsWith("mingw")
                val isPosix = isLinux || isApple
                val basePlatform = getKotlinBasePlatform(platform)
                if (isIos || isTvos) ssDependsOn(basePlatform, "appleIosTvos")
                if (isApple && !isWatchos) ssDependsOn(basePlatform, "appleNonWatchos")
                if (isPosix) ssDependsOn(basePlatform, "posix")
                if (isApple) ssDependsOn(basePlatform, "apple")
                if (isNative) ssDependsOn(basePlatform, "native")
                if (platform != basePlatform) ssDependsOn(platform, basePlatform)
            }
        }

        for (platform in kotlinPlatforms) {
            when (platform) {
                "jvm" -> kotlin.jvm {
                    compilerOptions {
                        this.jvmTarget.set(JVM_TARGET)
                    }
                }

                "js" -> kotlin.js {
                    outputModuleName = project.layout.projectDirectory.asFile.name
                    binaries.library()
                    generateTypeScriptDefinitions()
                    browser {
                        testTask {
                            useMocha {
                                timeout = "15s"
                            }
                        }
                    }
                    nodejs {
                        testTask {
                            useMocha {
                                // DocumentTest clones a 100,000-element tree, which can take over 15s on Node.
                                timeout = if (project.name == "ksoup-test") "30s" else "15s"
                            }
                        }
                    }
                }

                "wasm" -> {
                    kotlin.wasmJs {
                        browser {
                            testTask {
                                useMocha {
                                    timeout = "15s"
                                }
                            }
                        }
                        nodejs {
                            testTask {
                                useMocha {
                                    timeout = "15s"
                                }
                            }
                        }
                    }
                    kotlin.sourceSets {
                        ssDependsOn("wasmJs", "wasm")
                    }
                }

                "android" -> kotlin.androidTarget {}
                "linuxX64" -> kotlin.linuxX64()
                "linuxArm64" -> kotlin.linuxArm64()
                "tvosArm64" -> kotlin.tvosArm64()
                "tvosX64" -> kotlin.tvosX64()
                "tvosSimulatorArm64" -> kotlin.tvosSimulatorArm64()
                "macosX64" -> kotlin.macosX64()
                "macosArm64" -> kotlin.macosArm64()
                "iosArm64" -> kotlin.iosArm64()
                "iosSimulatorArm64" -> kotlin.iosSimulatorArm64()
                "iosX64" -> kotlin.iosX64()
                "watchosArm64" -> kotlin.watchosArm64()
                "watchosArm32" -> kotlin.watchosArm32()
                "watchosDeviceArm64" -> kotlin.watchosDeviceArm64()
                "watchosSimulatorArm64" -> kotlin.watchosSimulatorArm64()
                "mingwX64" -> kotlin.mingwX64()
                "androidNativeX86" -> kotlin.androidNativeX86()
                "androidNativeX64" -> kotlin.androidNativeX64()
                "androidNativeArm32" -> kotlin.androidNativeArm32()
                "androidNativeArm64" -> kotlin.androidNativeArm64()
            }
        }

        //kotlin.applyDefaultHierarchyTemplate()

        kotlin.sourceSets {
            // jvm, js, wasm, android, linuxX64, linuxArm64, tvosArm64, tvosX64, tvosSimulatorArm64, macosX64, macosArm64, iosArm64, iosSimulatorArm64, iosX64, watchosArm64, watchosArm32, watchosDeviceArm64, watchosSimulatorArm64, mingwX64

            for ((alias, platforms) in (kotlinAliases + kotlinBasePlatforms)) {
                if (alias in needed) {
                    ssDependsOn(alias, "common")
                    for (platform in platforms) ssDependsOn(platform, alias)
                }
            }
        }
        //println(" -> $platforms")

        dependencies {
            for (dep in deps) {
                if (dep.rplatform != "common" && dep.rplatform !in needed) continue
                add(
                    dep.configuration, when {
                        dep.path.contains('/') || dep.path.contains('\\') -> {
                            val realPath = dep.path.replace(Regex("[/\\\\]"), ":")
                            project(":$realPath")
                        }

                        dep.path.startsWith("$") -> {
                            when (dep.path) {
                                "\$kotlin-test", "\$kotlin.test" -> "org.jetbrains.kotlin:kotlin-test"
                                else -> {
                                    val result =
                                        libFinder.findLibrary(dep.path.replace("\$libs.", "").replace(".", "-"))
                                            .getOrNull()?.get()
                                    result?.toString() ?: TODO("Unknown ${dep.path}, $result")
                                }
                            }
                        }

                        else -> dep.path
                    }
                )
            }
        }

        for (target in kotlin.targets) {
            target.compilations.all {
                compileTaskProvider.configure {
                    compilerOptions {
                        suppressWarnings.set(true)
                    }
                }
            }
        }
    }

    fun configure() {
        val amperFile = File(project.projectDir, "module.yaml").takeIf { it.exists() } ?: return
        parseFile(amperFile)
        applyTo()
    }
}