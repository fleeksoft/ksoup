@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlin.experimental.ExperimentalNativeApi::class)

package com.fleeksoft.ksoup.internal

import kotlinx.cinterop.alloc
import kotlinx.cinterop.free
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.ptr
import platform.windows.CRITICAL_SECTION
import platform.windows.DeleteCriticalSection
import platform.windows.EnterCriticalSection
import platform.windows.InitializeCriticalSection
import platform.windows.LeaveCriticalSection
import kotlin.native.ref.createCleaner

internal actual class RecursiveMutex {
    private val mutex = nativeHeap.alloc<CRITICAL_SECTION>().ptr.also { InitializeCriticalSection(it) }

    @Suppress("unused")
    private val cleaner = createCleaner(mutex) {
        DeleteCriticalSection(it)
        nativeHeap.free(it)
    }

    actual fun lock() = EnterCriticalSection(mutex)
    actual fun unlock() = LeaveCriticalSection(mutex)
}
