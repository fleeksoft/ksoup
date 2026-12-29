package com.fleeksoft.ksoup.ported

import com.fleeksoft.ksoup.internal.LocalSlot

class ThreadLocal<T>(val defaultValue: () -> T) {
    private val slot = LocalSlot<T>()

    fun get(): T {
        return slot.value ?: defaultValue().also { slot.value = it }
    }

    fun setValue(value: T) {
        slot.value = value
    }
}
