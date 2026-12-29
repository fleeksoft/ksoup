package com.fleeksoft.ksoup.internal

internal expect class SyncLock() {
    fun <T> withLock(block: () -> T): T
}

internal expect class LocalSlot<T>() {
    var value: T?
}
