package com.fleeksoft.ksoup.internal

import kotlin.native.concurrent.ThreadLocal

internal actual class SyncLock {
    // Every element has a lock, but most never populate the child element cache.
    private val mutex by lazy { RecursiveMutex() }

    actual fun <T> withLock(block: () -> T): T {
        val lock = mutex
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }
}

internal expect class RecursiveMutex() {
    fun lock()
    fun unlock()
}

internal actual class LocalSlot<T> {
    private val key = WeakReference(this)

    @Suppress("UNCHECKED_CAST")
    actual var value: T?
        get() = ThreadValues.values[key] as T?
        set(value) {
            if (value == null) ThreadValues.values.remove(key)
            else ThreadValues.put(key, value)
        }
}

// Values stay on the owning thread. Weak keys let short-lived selector caches
// be reclaimed even when the worker thread outlives the selector.
@ThreadLocal
private object ThreadValues {
    val values = HashMap<WeakReference<*>, Any>()
    private var nextSweep = 32

    fun put(key: WeakReference<*>, value: Any) {
        if (values.size >= nextSweep) {
            values.keys.removeAll { it.get() == null }
            nextSweep = maxOf(32, values.size * 2)
        }
        values[key] = value
    }
}
