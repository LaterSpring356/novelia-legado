// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.performance

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class InteractionPhase {
    IDLE,
    INTENT,
    TRANSITIONING,
    SETTLED,
}

enum class PreloadPriority {
    ACTIVE,
    IDLE,
}

data class PreloadToken(val generation: Long)

class PreloadCoordinator(
    private val scope: CoroutineScope,
    initialPolicy: PreloadPolicy,
) {
    private val generation = AtomicLong(0L)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val _policy = MutableStateFlow(initialPolicy)
    private val _phase = MutableStateFlow(InteractionPhase.IDLE)

    val policy: StateFlow<PreloadPolicy> = _policy.asStateFlow()
    val phase: StateFlow<InteractionPhase> = _phase.asStateFlow()

    fun updatePolicy(policy: PreloadPolicy) {
        _policy.value = policy
    }

    fun beginIntent(reason: String): PreloadToken {
        jobs.values.forEach(Job::cancel)
        jobs.clear()
        _phase.value = InteractionPhase.INTENT
        return PreloadToken(generation.incrementAndGet()).also {
            PreloadEventSink.emit("preload.intent reason=$reason generation=${it.generation}")
        }
    }

    fun beginTransition(token: PreloadToken) {
        if (!isCurrent(token)) return
        _phase.value = InteractionPhase.TRANSITIONING
        PreloadEventSink.emit("preload.transition generation=${token.generation}")
    }

    fun settle(token: PreloadToken) {
        if (!isCurrent(token)) return
        _phase.value = InteractionPhase.SETTLED
        PreloadEventSink.emit("preload.settled generation=${token.generation}")
    }

    fun markIdle(token: PreloadToken) {
        if (!isCurrent(token)) return
        _phase.value = InteractionPhase.IDLE
    }

    fun isCurrent(token: PreloadToken): Boolean = generation.get() == token.generation

    fun cancelAll(reason: String) {
        jobs.values.forEach(Job::cancel)
        jobs.clear()
        PreloadEventSink.emit("preload.cancel reason=$reason")
    }

    fun schedule(
        key: String,
        token: PreloadToken,
        delayMillis: Long,
        priority: PreloadPriority = PreloadPriority.IDLE,
        block: suspend () -> Unit,
    ): Job? {
        if (!isCurrent(token)) return null
        jobs.remove(key)?.cancel()
        val job = scope.launch {
            delay(delayMillis)
            if (!isCurrent(token)) return@launch
            PreloadEventSink.emit("preload.start key=$key priority=${priority.name}")
            try {
                block()
                PreloadEventSink.emit("preload.end key=$key")
            } finally {
                jobs.remove(key)
            }
        }
        jobs[key] = job
        return job
    }
}

object PreloadEventSink {
    @Volatile
    var listener: ((String) -> Unit)? = null

    fun emit(event: String) {
        listener?.invoke(event)
    }
}
