package com.fleeksoft.ksoup.parser

import com.fleeksoft.ksoup.BuildConfig
import com.fleeksoft.ksoup.Platform
import com.fleeksoft.ksoup.System
import com.fleeksoft.ksoup.isJsOrWasm
import com.fleeksoft.ksoup.isWindows
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.nodes.Element
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue


/**
 * Longer running Parser tests.
 */
class ParserIT {

    @Test
    @Ignore // disabled by default now, as there more specific unconsume tests
    fun testIssue1251() {
        // https://github.com/jhy/Ksoup/issues/1251
        val str = StringBuilder("<a href=\"\"ca")
        for (countSpaces in 0..99999) {
            try {
                Parser.htmlParser().setTrackErrors(1).parseInput(str.toString(), "")
            } catch (e: Exception) {
                throw AssertionError("failed at length " + str.length, e)
            }
            str.insert(countSpaces, ' ')
        }
    }

    @Test
    fun handlesDeepStack() {
        if (Platform.isJsOrWasm() && BuildConfig.isGithubActions) {
//            The GitHub action is taking too much time.
            return
        }
        // inspired by http://sv.stargate.wikia.com/wiki/M2J
        // I didn't put it in the integration tests, because explorer and intellij kept dieing trying to preview/index it

        // Arrange
        val longBody = StringBuilder(500000)
        for (i in 0..24999) {
            longBody.append(i).append("<dl><dd>")
        }
        for (i in 0..24999) {
            longBody.append(i).append("</dd></dl>")
        }

        // Act
        val start = System.currentTimeMillis()
        val doc = Parser.parseBodyFragment(longBody.toString(), "")

        var depth = 1
        var el = doc.body()
        while (el.childrenSize() > 0) {
            el = el.child(0)
            depth++
        }


        // Assert
        assertEquals(1, doc.body().childrenSize())
        assertEquals(512, depth)
        assertEquals(25000, doc.select("dd").size)
        val elapsedMillis = System.currentTimeMillis() - start
        val timeoutSeconds = if (Platform.isWindows()) 60 else 40
        assertTrue(
            elapsedMillis < timeoutSeconds * 1_000L,
            "Expected runtime under $timeoutSeconds seconds, but took $elapsedMillis ms"
        )
    }

    @Test
    fun parserIsThreadSafe() = runTest {
        val html = "<div id=1><div id=2><div id=3>Text.</div></div></div>"
        val parser = Parser.htmlParser()
        val expectDoc: Document = parser.parseInput(html, "")

        val numCoroutines = 10
        val numLoops = 20
        val toCheck = List(numCoroutines) {
            async(Dispatchers.Default) {
                List(numLoops) { parser.parseInput(html, "") }
            }
        }.awaitAll().flatten()

        toCheck.forEach { doc ->
            assertTrue(doc.hasSameValue(expectDoc))
        }
    }

    @Test
    fun parserIsThreadSafeWithCloneAndAppend() = runTest {
        val html = "<div id=1><div id=2><div id=3></div></div></div>"
        val appendHtml = "<div id=4>Text.</div>"
        val parser = Parser.htmlParser()
        val baseDoc: Document = parser.parseInput(html, "")
        val baseElement: Element = baseDoc.expectFirst("#3")

        val numCoroutines = 10
        val numLoops = 20
        val toCheck = List(numCoroutines) {
            async(Dispatchers.Default) {
                List(numLoops) { baseElement.clone().apply { append(appendHtml) } }
            }
        }.awaitAll().flatten()

        baseElement.append(appendHtml)
        toCheck.forEach { element ->
            assertTrue(element.hasSameValue(baseElement))
        }
    }
}
