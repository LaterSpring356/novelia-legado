package io.novelia.app.help

import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class StartupTaskQueueTest {

    @Test
    fun `failed task is reported and later tasks still run`() = kotlinx.coroutines.test.runTest {
        val events = mutableListOf<String>()
        val failures = mutableListOf<String>()
        val queue = StartupTaskQueue(
            onStart = { name -> events += "start:$name" },
            onComplete = { name, _ -> events += "done:$name" },
            onFailure = { name, _ -> failures += name },
        )

        queue.run("firebase") { error("unavailable") }
        queue.run("rhino") { events += "rhino:init" }

        assertEquals(listOf("firebase"), failures)
        assertEquals(
            listOf(
                "start:firebase",
                "done:firebase",
                "start:rhino",
                "rhino:init",
                "done:rhino",
            ),
            events,
        )
    }

    @Test
    fun `cancellation propagates and does not run later tasks`() = kotlinx.coroutines.test.runTest {
        val events = mutableListOf<String>()
        val queue = StartupTaskQueue(
            onStart = { name -> events += "start:$name" },
            onComplete = { name, _ -> events += "done:$name" },
            onFailure = { name, _ -> events += "failed:$name" },
        )

        try {
            queue.run("cancel") { throw kotlinx.coroutines.CancellationException("stop") }
            fail("cancellation should propagate")
        } catch (_: kotlinx.coroutines.CancellationException) {
        }

        assertEquals(listOf("start:cancel", "done:cancel"), events)
    }
}
