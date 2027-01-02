@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fleeksoft.ksoup.io.internal

import com.fleeksoft.io.InputStream
import com.fleeksoft.io.exception.IOException
import kotlinx.cinterop.*
import platform.zlib.*

internal actual fun gzipInputStream(input: InputStream): InputStream = GzipInputStream(input)

private class GzipInputStream(private val input: InputStream) : InputStream() {
    private val compressed = ByteArray(8192)
    private val state = nativeHeap.alloc<z_stream>()
    private var limit = 0
    private var memberEnded = false
    private var closed = false

    init {
        state.zalloc = null
        state.zfree = null
        state.opaque = null
        state.avail_in = 0u
        // Use the full DEFLATE window and require a gzip header and trailer.
        if (inflateInit2(state.ptr, 15 + 16) != Z_OK) {
            nativeHeap.free(state.ptr)
            throw IOException("Could not initialize gzip decoder")
        }
    }

    override fun read(): Int {
        val byte = ByteArray(1)
        return if (read(byte, 0, 1) == -1) -1 else byte[0].toInt() and 0xff
    }

    override fun read(bytes: ByteArray, off: Int, len: Int): Int {
        if (closed) throw IOException("Stream closed")
        if (off < 0 || len < 0 || off > bytes.size - len) throw IndexOutOfBoundsException()
        if (len == 0) return 0

        while (true) {
            if (state.avail_in == 0u) {
                limit = input.read(compressed, 0, compressed.size)
                if (limit < 0) {
                    if (memberEnded) return -1
                    throw IOException("Truncated gzip stream")
                }
                state.avail_in = limit.toUInt()
            }
            // A gzip file can contain concatenated members.
            if (memberEnded) {
                if (inflateReset(state.ptr) != Z_OK) throw IOException("Could not reset gzip decoder")
                memberEnded = false
            }
            val offset = limit - state.avail_in.toInt()
            val status = compressed.usePinned { src ->
                bytes.usePinned { dst ->
                    state.next_in = src.addressOf(offset).reinterpret()
                    state.next_out = dst.addressOf(off).reinterpret()
                    state.avail_out = len.toUInt()
                    inflate(state.ptr, Z_NO_FLUSH)
                }
            }
            when (status) {
                Z_STREAM_END -> memberEnded = true
                Z_OK -> Unit
                else -> throw IOException("Invalid gzip stream (zlib code $status)")
            }
            val count = len - state.avail_out.toInt()
            if (count > 0) return count
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        inflateEnd(state.ptr)
        nativeHeap.free(state.ptr)
        input.close()
    }
}
