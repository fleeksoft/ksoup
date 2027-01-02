package com.fleeksoft.ksoup

import com.fleeksoft.io.InputStream
import com.fleeksoft.io.kotlinx.asInputStream
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.parser.Parser
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

object TestHelper {

    private fun isGzip(resource: String) = resource.endsWith(".gz") || resource.endsWith(".z")

    fun readGzipResource(resource: String): InputStream {
        return readFile("${BuildConfig.UNPACKED_RESOURCES}/$resource")
    }

    fun readResource(resource: String): InputStream {
        return if (isGzip(resource)) readGzipResource(resource) else readFile(getResourceAbsolutePath(resource))
    }

    fun getResourceAbsolutePath(resourceName: String): String {
        return "${BuildConfig.RESOURCES}/$resourceName"
    }

    fun readResourceAsString(resourceName: String): String {
        return readResource(resourceName).use { it.readAllBytes().decodeToString() }
    }

    fun resourceFilePathToStream(resource: String): InputStream = readResource(resource)

    private fun readFile(path: String): InputStream {
        return SystemFileSystem.source(Path(path)).buffered().asInputStream()
    }

    suspend fun parseResource(
        resourceName: String,
        baseUri: String = "",
        charsetName: String? = null,
        parser: Parser = Parser.htmlParser()
    ): Document {
        // Exercise gzip handling in the parser. Only callers asking for fixture text need the unpacked copy.
        return if (!canReadResourceFile()) {
            val input = readFile(getResourceAbsolutePath(resourceName))
            Ksoup.parseInput(input = input, baseUri = baseUri, charsetName = charsetName, parser = parser)
        } else {
            val input: String = getResourceAbsolutePath(resourceName)
            Ksoup.parseFile(filePath = input, charsetName = charsetName, baseUri = baseUri, parser = parser)
        }
    }

    fun isShiftJsSupported(): Boolean = Platform.isJvmOrAndroid()

    fun isUtf16Supported(): Boolean = true

    //    fun isUtf32Supported(): Boolean = !(Platform.isJsOrWasm() || Platform.isWindows() || Platform.isLinux())
    fun isUtf32Supported(): Boolean = true

    fun isEUCKRSupported(): Boolean = true

    fun isGB2312Supported(): Boolean = true

    fun canReadResourceFile(): Boolean = Platform.isWasmJs().not() && BuildConfig.isCore.not()
}
