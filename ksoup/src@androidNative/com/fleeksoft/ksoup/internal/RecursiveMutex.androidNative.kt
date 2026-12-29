@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlin.experimental.ExperimentalNativeApi::class)

package com.fleeksoft.ksoup.internal

import kotlinx.cinterop.*
import platform.posix.*
import kotlin.native.ref.createCleaner

internal actual class RecursiveMutex {
    private val mutex = memScoped {
        // Bionic uses different widths on 32- and 64-bit ABIs. Use its native type on each.
        @OptIn(UnsafeNumber::class)
        val attributes = alloc<pthread_mutexattr_tVar>().ptr
        check(pthread_mutexattr_init(attributes) == 0)
        defer { pthread_mutexattr_destroy(attributes) }
        check(pthread_mutexattr_settype(attributes, PTHREAD_MUTEX_RECURSIVE.convert()) == 0)
        val pointer = nativeHeap.alloc<pthread_mutex_t>().ptr
        if (pthread_mutex_init(pointer, attributes) != 0) {
            nativeHeap.free(pointer)
            error("Could not initialize recursive mutex")
        }
        pointer
    }

    @Suppress("unused")
    private val cleaner = createCleaner(mutex) {
        if (pthread_mutex_destroy(it) == 0) nativeHeap.free(it)
    }

    actual fun lock() = check(pthread_mutex_lock(mutex) == 0)
    actual fun unlock() = check(pthread_mutex_unlock(mutex) == 0)
}
