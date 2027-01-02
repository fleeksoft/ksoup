package com.fleeksoft.ksoup.io.internal

import com.fleeksoft.io.InputStream
import com.fleeksoft.io.exception.IOException
import com.fleeksoft.io.kotlinx.asInputStream
import com.fleeksoft.io.kotlinx.asSource
import dev.karmakrafts.kompress.gzip.ungzip
import kotlinx.io.Buffer

internal actual fun gzipInputStream(input: InputStream): InputStream {
    val output = Buffer()
    var foundMember = false
    input.asSource().ungzip().use { archive ->
        archive.forEachEntry { _, chunk, readNext ->
            foundMember = true
            while (readNext()) chunk.transferTo(output)
        }
    }
    if (!foundMember) throw IOException("Incomplete gzip stream")
    return output.asInputStream()
}
