package com.fleeksoft.ksoup.network

import com.fleeksoft.ksoup.parser.Parser
import io.ktor.client.HttpClient
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ClientLifecycleTest {
    @Test
    fun closesOwnedClientWhenRequestThrows() = runTest {
        val failure = IllegalStateException("request failed")
        var owned: HttpClient? = null
        try {
            val thrown = assertFailsWith<IllegalStateException> {
                parseResponse(null, Parser.htmlParser()) { client ->
                    owned = client
                    throw failure
                }
            }
            assertSame(failure, thrown)
            assertTrue(requireNotNull(owned).coroutineContext.job.isCompleted)
        } finally {
            owned?.close()
        }
    }
}
