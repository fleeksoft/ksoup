package com.fleeksoft.ksoup.internal

object URLUtil {
    fun resolve(base: String, relative: String): String {
        if (relative.isEmpty()) return base

        // If the relative URL is already absolute (has a scheme), return it
        if (isAbsoluteUrl(relative)) {
            return relative
        }

        if (!isAbsoluteUrl(base)) {
            // At least one absolute link required
            return ""
        }

        // Parse the base URL into components (scheme, authority, path, query)
        val baseUrl = parseUrl(base)

        // Handle protocol-relative URLs (e.g. "//example.com/one")
        if (relative.startsWith("//")) {
            return baseUrl.scheme + ":" + relative
        }

        // Handle fragment or query-relative URLs
        if (relative.startsWith("?")) {
            return "${baseUrl.scheme}:${baseUrl.schemeSeparator}${baseUrl.authority}${baseUrl.path}$relative"
        }
        if (relative.startsWith("#")) {
            return "${baseUrl.scheme}:${baseUrl.schemeSeparator}${baseUrl.authority}${baseUrl.path}${baseUrl.query ?: ""}$relative"
        }

        // If the relative URL starts with "/", it's an absolute path on the current authority
        val resolvedPath = if (relative.startsWith("/")) {
            relative
        } else {
            mergePaths(baseUrl.path, relative)
        }

        // Dot segments have meaning only in the path.
        val end = resolvedPath.indexOfAny(charArrayOf('?', '#')).let { if (it < 0) resolvedPath.length else it }
        val path = normalizePath(resolvedPath.substring(0, end), addRoot = baseUrl.authority.isNotEmpty())
        return "${baseUrl.scheme}:${baseUrl.schemeSeparator}${baseUrl.authority}$path${resolvedPath.substring(end)}"
    }

    // RFC 3986 section 3.1: only a leading scheme makes a reference absolute.
    private val schemePrefix = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

    private fun isAbsoluteUrl(url: String): Boolean = schemePrefix.containsMatchIn(url)

    private fun mergePaths(basePath: String, relativePath: String): String {
        val baseDir = if (basePath.endsWith("/")) basePath else basePath.substring(0, basePath.lastIndexOf('/') + 1)
        return baseDir + relativePath
    }

    private fun normalizePath(path: String, addRoot: Boolean): String {
        // The root slash is handled separately. All subsequent empty segments are significant.
        val segments = path.removePrefix("/").split('/')
        val result = mutableListOf<String>()

        segments.forEachIndexed { index, segment ->
            if (segment == "." || segment == "..") {
                if (segment == ".." && result.isNotEmpty()) result.removeAt(result.lastIndex)
                if (index == segments.lastIndex) result.add("") // preserve the directory's trailing slash
            } else {
                result.add(segment)
            }
        }

        return (if (addRoot) "/" else "") + result.joinToString("/")
    }

    private data class ParsedUrl(
        val scheme: String,
        val schemeSeparator: String,
        val authority: String,
        val path: String,
        val query: String?
    )

    private fun parseUrl(url: String): ParsedUrl {
        // A fragment can contain '?' and both the query and fragment can contain '/'.
        val withoutFragment = url.substringBefore('#')
        val queryStart = withoutFragment.indexOf('?')
        val query = if (queryStart >= 0) withoutFragment.substring(queryStart) else null
        val base = if (queryStart >= 0) withoutFragment.substring(0, queryStart) else withoutFragment

        // resolve() has already checked that the base starts with a scheme.
        val schemeEnd = base.indexOf(':')
        val scheme = base.substring(0, schemeEnd)
        val separator = when {
            base.startsWith("//", schemeEnd + 1) -> "//"
            base.startsWith("/", schemeEnd + 1) -> "/"
            else -> ""
        }
        val remaining = base.substring(schemeEnd + 1 + separator.length)
        if (separator == "/") { // e.g. file:/etc/
            return ParsedUrl(scheme, separator, "", remaining, query)
        }
        val authority = remaining.substringBefore('/')
        return ParsedUrl(scheme, separator, authority, remaining.substring(authority.length), query)
    }

}
