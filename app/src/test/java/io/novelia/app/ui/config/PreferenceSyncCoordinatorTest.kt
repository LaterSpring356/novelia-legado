package io.novelia.app.ui.config

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PreferenceSyncCoordinatorTest {

    @Test
    fun `activate collects DataStore once and dispatches changes`() = runTest {
        val updates = MutableSharedFlow<androidx.datastore.preferences.core.Preferences>(
            extraBufferCapacity = 1
        )
        var collectionCount = 0
        val coordinator = PreferenceSyncCoordinator(
            dataFlow = updates.onStart { collectionCount++ },
            scope = backgroundScope,
        )
        val received = mutableListOf<Any>()
        coordinator.register(
            key = "count",
            read = { readPreferenceValue(it, "count", 0) },
            onChange = received::add,
        )

        coordinator.activate()
        coordinator.activate()
        runCurrent()
        updates.emit(mutablePreferencesOf(intPreferencesKey("count") to 7))
        runCurrent()

        assertEquals(1, collectionCount)
        assertEquals(listOf(7), received)
    }

    @Test
    fun `unregister stops delivery`() = runTest {
        val updates = MutableSharedFlow<androidx.datastore.preferences.core.Preferences>()
        val coordinator = PreferenceSyncCoordinator(updates, backgroundScope)
        val received = mutableListOf<Any>()
        val unregister = coordinator.register(
            key = "enabled",
            read = { readPreferenceValue(it, "enabled", false) },
            onChange = received::add,
        )
        coordinator.activate()
        runCurrent()
        updates.emit(mutablePreferencesOf(booleanPreferencesKey("enabled") to true))
        runCurrent()
        unregister()
        updates.emit(mutablePreferencesOf(booleanPreferencesKey("enabled") to false))
        runCurrent()

        assertEquals(listOf(true), received)
    }

    @Test
    fun `late registration receives the latest snapshot`() = runTest {
        val updates = MutableSharedFlow<androidx.datastore.preferences.core.Preferences>()
        val coordinator = PreferenceSyncCoordinator(updates, backgroundScope)
        coordinator.activate()
        runCurrent()
        updates.emit(mutablePreferencesOf(stringPreferencesKey("value") to "latest"))
        runCurrent()

        val received = mutableListOf<Any>()
        coordinator.register(
            key = "value",
            read = { prefs -> readPreferenceValue(prefs, "value", "") },
            onChange = received::add,
        )

        assertEquals(listOf("latest"), received)
    }

    @Test
    fun `concurrent registration receives one snapshot per observer`() = runTest {
        val updates = MutableSharedFlow<androidx.datastore.preferences.core.Preferences>()
        val coordinator = PreferenceSyncCoordinator(updates, backgroundScope)
        val received = java.util.concurrent.atomic.AtomicInteger()
        repeat(32) {
            launch {
                coordinator.register(
                    key = "value",
                    read = { prefs -> readPreferenceValue(prefs, "value", "") },
                    onChange = { received.incrementAndGet() },
                )
            }
        }
        runCurrent()
        coordinator.activate()
        runCurrent()
        updates.emit(mutablePreferencesOf(stringPreferencesKey("value") to "ready"))
        runCurrent()

        assertEquals(32, received.get())
    }

    @Test
    fun `typed values reconcile from native and legacy string storage`() {
        val prefs = mutablePreferencesOf(
            intPreferencesKey("native") to 4,
            stringPreferencesKey("legacy") to "9",
        )

        assertEquals(4, readPreferenceValue(prefs, "native", 0))
        assertEquals(9, readPreferenceValue(prefs, "legacy", 0))
        assertNull(readPreferenceValue(prefs, "missing", null as String?))
    }
}
