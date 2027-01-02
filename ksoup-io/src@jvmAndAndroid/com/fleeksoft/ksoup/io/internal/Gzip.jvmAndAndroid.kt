package com.fleeksoft.ksoup.io.internal

import com.fleeksoft.io.InputStream
import java.util.zip.GZIPInputStream

internal actual fun gzipInputStream(input: InputStream): InputStream = GZIPInputStream(input)
