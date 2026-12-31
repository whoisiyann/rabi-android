package com.rabicheck.app.ui.centers

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withTimeoutOrNull

internal interface StreetMap {
    // Start loading map
    fun load(onLoaded: () -> Unit, onError: () -> Unit)
    // Close street map
    fun close()
}

// Continue cleanup after failures
internal fun releaseMap(vararg steps: () -> Unit) {
    for (step in steps) {
        try {
            step()
        } catch (_: RuntimeException) {
            continue
        }
    }
}

// Isolate map loading attempts
internal suspend fun runMapSession(
    online: Flow<Boolean>,
    create: () -> StreetMap?,
    showStreetMap: (Boolean) -> Unit,
) {
    online.distinctUntilChanged().collectLatest { connected ->
        if (!connected) return@collectLatest
        val layer = create() ?: return@collectLatest
        val loaded = CompletableDeferred<Boolean>()
        val failed = CompletableDeferred<Unit>()
        try {
            layer.load(
                onLoaded = { loaded.complete(true) },
                onError = {
                    loaded.complete(false)
                    failed.complete(Unit)
                },
            )
            // Keep overview interactive while loading
            val ready = withTimeoutOrNull(45_000) { loaded.await() }
            if (ready == true && !failed.isCompleted) {
                showStreetMap(true)
                failed.await()
            }
        } finally {
            showStreetMap(false)
            layer.close()
        }
    }
}
