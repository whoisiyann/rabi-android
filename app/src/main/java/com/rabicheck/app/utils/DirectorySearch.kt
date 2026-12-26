package com.rabicheck.app.utils

internal fun String.matchesDirectoryPrefix(prefix: String): Boolean =
    startsWith(prefix, ignoreCase = true)
