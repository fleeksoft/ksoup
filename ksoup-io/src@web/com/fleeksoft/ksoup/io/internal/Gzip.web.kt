package com.fleeksoft.ksoup.io.internal

import com.fleeksoft.io.InputStream
import com.fleeksoft.io.kotlinx.asInputStream
import com.fleeksoft.io.kotlinx.asSource
import com.rafambn.kflate.KFlate
import com.rafambn.kflate.decompression.Gzip
import kotlinx.io.Buffer

internal actual fun gzipInputStream(input: InputStream): InputStream {
    val output = Buffer()
    input.asSource().use { source ->
        KFlate.decompress(Gzip(), source, output)
    }
    return output.asInputStream()
}
