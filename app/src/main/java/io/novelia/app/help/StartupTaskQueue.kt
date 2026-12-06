package io.novelia.app.help

import kotlinx.coroutines.CancellationException

internal class StartupTaskQueue(
    private val onStart: (String) -> Unit = {},
    private val onComplete: (String, Long) -> Unit = { _, _ -> },
    private val onFailure: (String, Throwable) -> Unit,
) {
    suspend fun run(name: String, task: suspend () -> Unit) {
        val startedAt = System.nanoTime()
        onStart(name)
        try {
            task()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            onFailure(name, exception)
        } finally {
            onComplete(name, (System.nanoTime() - startedAt) / 1_000_000)
        }
    }
}

