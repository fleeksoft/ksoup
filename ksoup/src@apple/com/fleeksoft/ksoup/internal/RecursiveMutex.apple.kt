package com.fleeksoft.ksoup.internal

import platform.Foundation.NSRecursiveLock

internal actual class RecursiveMutex {
    private val mutex = NSRecursiveLock()

    actual fun lock() = mutex.lock()
    actual fun unlock() = mutex.unlock()
}
