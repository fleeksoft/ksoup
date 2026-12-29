package com.fleeksoft.ksoup.internal

// JS, Wasm/JS and Wasm/WASI run synchronous code on one thread per runtime instance.
internal actual class SyncLock {
    actual fun <T> withLock(block: () -> T): T = block()
}

internal actual class LocalSlot<T> {
    actual var value: T? = null
}
