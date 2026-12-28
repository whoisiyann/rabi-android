package com.rabicheck.app.ui.centers

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withTimeoutOrNull

internal interface StreetMap {
    fun load(onLoaded: () -> Unit, onError: () -> Unit)
    fun close()
}

// A disconnected renderer may reject one lifecycle call. Still release the other resources.
internal fun releaseMap(vararg steps: () -> Unit) {
    for (step in steps) {
        try {
            step()
        } catch (_: RuntimeException) {
            continue
        }
    }
}

// Each attempt owns its callbacks. A late tile from a discarded map cannot reveal its replacement.
internal suspend fun runMapSession(
    configured: Boolean,
    online: Flow<Boolean>,
    create: () -> StreetMap?,
    showStreetMap: (Boolean) -> Unit,
) {
    if (!configured) return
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
            if (withTimeoutOrNull(12_000) { loaded.await() } == true && !failed.isCompleted) {
                showStreetMap(true)
                failed.await()
            }
        } finally {
            showStreetMap(false)
            layer.close()
        }
    }
}
