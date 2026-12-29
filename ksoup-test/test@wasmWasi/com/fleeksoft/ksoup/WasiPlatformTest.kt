package com.fleeksoft.ksoup

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WasiPlatformTest {
    @Test
    fun testWasiIsDistinctFromWasmJs() {
        assertEquals(PlatformType.WASM_WASI, Platform.current)
        assertTrue(Platform.isWasmWasi())
        assertTrue(Platform.isJsOrWasm())
        assertFalse(Platform.isWasmJs())
    }
}
