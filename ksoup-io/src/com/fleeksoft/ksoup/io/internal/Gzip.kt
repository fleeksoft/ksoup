package com.fleeksoft.ksoup.io.internal

import com.fleeksoft.io.InputStream

/** The returned stream owns [input]. */
internal expect fun gzipInputStream(input: InputStream): InputStream
