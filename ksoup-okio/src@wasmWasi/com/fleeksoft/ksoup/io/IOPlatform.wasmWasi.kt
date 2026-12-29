package com.fleeksoft.ksoup.io

import com.fleeksoft.io.kotlinx.asInputStream
import com.fleeksoft.io.okio.asSource
import kotlinx.io.files.Path as IoPath
import kotlinx.io.files.SystemFileSystem
import okio.Path
import okio.Source

// Okio has no FileSystem.SYSTEM on WASI. Read through the host's preopened directories.
actual fun readFile(file: Path): Source =
    SystemFileSystem.source(IoPath(file.toString())).asInputStream().asSource()
