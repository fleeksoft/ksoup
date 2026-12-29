package com.fleeksoft.ksoup.integration

import com.fleeksoft.io.byteInputStream
import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.TestHelper
import com.fleeksoft.ksoup.integration.FuzzFixesIT.Companion.fuzzTestFiles
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.parameterizedTest
import com.fleeksoft.ksoup.parseInput
import com.fleeksoft.ksoup.parser.Parser
import kotlin.test.Test
import kotlin.test.assertNotNull

class FuzzFixesTest {
    @Test
    fun blankAbsAttr() {
        // https://github.com/jhy/jsoup/issues/1541
        val html = "b<bodY abs: abs:abs: abs:abs:abs>"
        val doc = Ksoup.parse(html)
        assertNotNull(doc)
    }

    @Test
    fun bookmark() {
        // https://github.com/jhy/jsoup/issues/1576
        val html = "<?a<U<P<A "
        val doc: Document = Ksoup.parse(html)
        assertNotNull(doc)

        val xmlDoc: Document = Parser.xmlParser().parseInput(html, "")
        assertNotNull(xmlDoc)
    }

    @Test
    fun fragment() {
        Parser.htmlParser().parseFragmentInput("<frameset>>l\u0000<\u0000<ditl>\u0000< \\", Element("colgroup"), "")
    }

    // Parsing is synchronous and the full corpus can exceed runTest's one-minute timeout on simulators.
    @Test
    fun testHtmlParse() = parseFuzzFiles { Parser.htmlParser() }

    @Test
    fun testHtmlFragmentParse() = parameterizedTest(fuzzTestFiles) { fuzzFile ->
        val html = TestHelper.readResourceAsString(fuzzFile)
        assertNotNull(Ksoup.parseBodyFragment(html))
    }

    @Test
    fun testXmlParse() = parseFuzzFiles { Parser.xmlParser() }

    private fun parseFuzzFiles(newParser: () -> Parser) {
        parameterizedTest(fuzzTestFiles) { fuzzFile ->
            val content = TestHelper.readResourceAsString(fuzzFile)
            for (baseUri in listOf("https://example.com/", "")) {
                // parseInput closes the stream, so each base URI needs a fresh one.
                val doc = Ksoup.parseInput(content.byteInputStream(), baseUri = baseUri, charsetName = "UTF-8", parser = newParser())
                assertNotNull(doc)
            }
        }
    }
}
