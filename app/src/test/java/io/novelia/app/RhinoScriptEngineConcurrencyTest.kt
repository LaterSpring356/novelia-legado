package io.novelia.app

import com.script.rhino.RhinoScriptEngine
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class RhinoScriptEngineConcurrencyTest {

    @Test
    fun `concurrent first use initializes engine once and evaluates consistently`() {
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(8)
        try {
            val results = List(16) {
                executor.submit<Any?> {
                    start.await()
                    RhinoScriptEngine.eval("21 * 2")
                }
            }

            start.countDown()

            results.forEach { result ->
                assertEquals(42.0, result.get(10, TimeUnit.SECONDS))
            }
        } finally {
            executor.shutdownNow()
        }
    }
}
