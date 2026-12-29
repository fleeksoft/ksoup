package com.fleeksoft.ksoup.internal

internal actual class SyncLock {
    actual fun <T> withLock(block: () -> T): T = synchronized(this, block)
}

internal actual class LocalSlot<T> : java.lang.ThreadLocal<T?>() {
    actual var value: T?
        get() = super.get()
        set(value) = super.set(value)
}
