package com.fleeksoft.ksoup.internal

import com.fleeksoft.ksoup.Platform
import com.fleeksoft.ksoup.isJsOrWasm
import com.fleeksoft.ksoup.ported.ThreadLocal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class ThreadLocalTest {
    @Test
    fun valuesAreLazyIndependentAndResettable() {
        var calls = 0
        val local = ThreadLocal<Int?> { ++calls }
        assertEquals(0, calls)
        assertEquals(1, local.get())
        assertEquals(1, local.get())
        local.setValue(42)
        val others = List(128) { index -> ThreadLocal { index } }
        others.forEachIndexed { index, other -> assertEquals(index, other.get()) }
        assertEquals(42, local.get())
        local.setValue(null)
        assertEquals(2, local.get())
    }

    @Test
    fun workerHasItsOwnValue() = runTest {
        if (Platform.isJsOrWasm()) return@runTest
        val local = ThreadLocal { Any() }
        val original = local.get()
        withContext(Dispatchers.Default) {
            assertNotSame(original, local.get())
            val replacement = Any()
            local.setValue(replacement)
            assertSame(replacement, local.get())
        }
        assertSame(original, local.get())
    }
}
