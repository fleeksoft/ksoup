package com.fleeksoft.ksoup

import com.fleeksoft.io.kotlinx.asInputStream
import com.fleeksoft.io.FilterInputStream
import com.fleeksoft.io.inputStream
import com.fleeksoft.ksoup.helper.DataUtil
import com.fleeksoft.ksoup.parser.Parser
import kotlinx.coroutines.test.runTest
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class GzipTest {

    @Test
    fun parsesOriginalCompressedFixtures() = runTest {
        for (name in listOf("gzip.html.gz", "gzip.html.z")) {
            val file = TestHelper.getResourceAbsolutePath("htmltests/$name")
            val base = "https://example.org/page"
            val doc = if (TestHelper.canReadResourceFile()) {
                Ksoup.parseFile(filePath = file, baseUri = base)
            } else {
                Ksoup.parseInput(SystemFileSystem.source(Path(file)).asInputStream(), base)
            }
            assertEquals("Gzip test", doc.title(), name)
            assertEquals("This is a gzipped HTML file.", doc.body().text())
            assertEquals(base, doc.baseUri())
        }
    }

    @Test
    fun streamsCompressedInputBeforeCharsetDetection() {
        val file = TestHelper.getResourceAbsolutePath("bomtests/bom_utf8.html.gz")
        val input = SystemFileSystem.source(Path(file)).asInputStream()
        val doc = DataUtil.streamParser(input, "", null, Parser.htmlParser()).complete()
        assertEquals("OK", doc.title())
        assertEquals("UTF-8", doc.charset().name())
    }

    @Test
    fun rejectsTruncatedGzipAndClosesInput() {
        val input = object : FilterInputStream(byteArrayOf(0x1f, 0x8b.toByte(), 8, 0).inputStream()) {
            var closed = false
            override fun close() {
                closed = true
                super.close()
            }
        }
        assertFails { Ksoup.parseInput(input, "") }
        assertTrue(input.closed)
    }

    @Test
    fun testReadGzipFile() = runTest {
        val gzipFileStr = TestHelper.readResourceAsString("htmltests/gzip.html.gz")
        val expected = """<title>Gzip test</title>

<p>This is a gzipped HTML file.</p>

"""
        assertEquals(expected, gzipFileStr)
    }
}
