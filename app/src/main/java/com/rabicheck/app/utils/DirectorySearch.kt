package com.rabicheck.app.utils

// Match starting letters
internal fun String.matchesDirectoryPrefix(prefix: String): Boolean =
    startsWith(prefix, ignoreCase = true)
