package com.github.lxyan2333.bedrockminer.client.breaking

import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Lets coroutines wait for client ticks. */
object ClientTickScheduler {
    private val waiting = mutableListOf<CancellableContinuation<Unit>>()

    fun onTick() {
        val ready = waiting.toList()
        waiting.clear()
        ready.forEach { if (it.isActive) it.resume(Unit) }

        BlockBreaker.removeGhostBlocks()
    }

    suspend fun awaitTicks(count: Int = 1) {
        repeat(count) {
            suspendCancellableCoroutine { waiting.add(it) }
        }
    }
}
