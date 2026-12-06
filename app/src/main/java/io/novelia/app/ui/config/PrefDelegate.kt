package io.novelia.app.ui.config

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import io.novelia.app.data.repository.dataStore
import io.novelia.app.help.config.DsSync
import io.novelia.app.utils.getPrefBoolean
import io.novelia.app.utils.getPrefFloat
import io.novelia.app.utils.getPrefInt
import io.novelia.app.utils.getPrefLong
import io.novelia.app.utils.getPrefString
import io.novelia.app.utils.putPrefBoolean
import io.novelia.app.utils.putPrefFloat
import io.novelia.app.utils.putPrefInt
import io.novelia.app.utils.putPrefLong
import io.novelia.app.utils.putPrefString
import io.novelia.app.utils.putPrefStringSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import splitties.init.appCtx
import java.io.IOException
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

interface PrefDelegate<T> : ReadWriteProperty<Any?, T> {
    val state: State<T>
    fun dispose()
}

/** One app-level DataStore collector shared by all preference delegates. */
internal class PreferenceSyncCoordinator(
    private val dataFlow: Flow<Preferences>,
    private val scope: CoroutineScope,
) {
    private data class Observer(
        val read: (Preferences) -> Any?,
        val onChange: (Any) -> Unit,
        val active: java.util.concurrent.atomic.AtomicBoolean =
            java.util.concurrent.atomic.AtomicBoolean(true),
    )

    private val lock = Any()
    private val observers = mutableMapOf<String, MutableSet<Observer>>()
    private var latest: Preferences? = null
    private var latestVersion = 0L
    private var collectionJob: Job? = null

    fun register(
        key: String,
        read: (Preferences) -> Any?,
        onChange: (Any) -> Unit,
    ): () -> Unit {
        val observer = Observer(read, onChange)
        val current = synchronized(lock) {
            observers.getOrPut(key) { linkedSetOf() }.add(observer)
            latest?.let { preferences ->
                ObserverSnapshot(latestVersion, read(preferences))
            }
        }
        current?.let { snapshot ->
            snapshot.value?.let { value ->
                val shouldDeliver = synchronized(lock) {
                    observer.active.get() && latestVersion == snapshot.version
                }
                if (shouldDeliver) onChange(value)
            }
        }
        return {
            observer.active.set(false)
            synchronized(lock) {
                observers[key]?.remove(observer)
                if (observers[key].isNullOrEmpty()) observers.remove(key)
            }
        }
    }

    private data class ObserverSnapshot(val version: Long, val value: Any?)

    fun activate() {
        synchronized(lock) {
            if (collectionJob != null) return
            collectionJob = scope.launch {
                dataFlow
                    .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
                    .distinctUntilChanged()
                    .collect { prefs ->
                        val callbacks = synchronized(lock) {
                            latest = prefs
                            latestVersion++
                            observers.flatMap { (key, keyObservers) ->
                                keyObservers.mapNotNull { observer ->
                                    observer.read(prefs)?.let { value -> observer to value }
                                }
                            }
                        }
                        callbacks.forEach { (observer, value) ->
                            if (observer.active.get()) observer.onChange(value)
                        }
                    }
            }
        }
    }
}

internal object AppPreferenceSyncCoordinator {
    private val coordinator by lazy {
        PreferenceSyncCoordinator(
            dataFlow = appCtx.dataStore.data,
            scope = CoroutineScope(SupervisorJob() + kotlinx.coroutines.Dispatchers.IO),
        )
    }

    fun register(
        key: String,
        read: (Preferences) -> Any?,
        onChange: (Any) -> Unit,
    ) = coordinator.register(key, read, onChange)

    fun activate() = coordinator.activate()
}

class PrefStateDelegate<T>(private val delegate: PrefDelegate<T>) : ReadWriteProperty<Any?, T> by delegate {
    val state: State<T> get() = delegate.state
}

fun <T> prefDelegate(
    key: String,
    defaultValue: T,
    lifecycleOwner: LifecycleOwner? = null,
    sync: Boolean = false,
    onValueChange: ((T) -> Unit)? = null
): PrefDelegate<T> {
    return object : PrefDelegate<T>, DefaultLifecycleObserver {
        private var _value: MutableState<T>
        override val state: State<T> get() = _value

        @Volatile
        private var currentValue: T = defaultValue
        private var unregister: (() -> Unit)? = null

        // 单并发调度器保证同一 key 的 DataStore 写入按提交顺序落盘
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        private val dsWriteScope =
            CoroutineScope(kotlinx.coroutines.Dispatchers.IO.limitedParallelism(1))

        init {
            // Cold-start critical path: ThemeConfig / BookshelfConfig construct dozens of
            // delegates at once. runBlocking DataStore per key freezes the main thread.
            // SP is the dual-write companion (see setValue) and is fast/sync.
            // DS observer reconciles if values differ after migration / cross-process writes.
            val initialValue = readFromSpFast()
            _value = mutableStateOf(initialValue)
            currentValue = initialValue

            unregister = AppPreferenceSyncCoordinator.register(key, ::readFromDataStore) { value ->
                @Suppress("UNCHECKED_CAST")
                val dsValue = value as T
                if (currentValue != dsValue) {
                    updateValue(dsValue)
                    onValueChange?.invoke(dsValue)
                }
            }
            // 注册生命周期观察者（如果有）
            if (lifecycleOwner != null) {
                lifecycleOwner.lifecycle.addObserver(this)
            }
        }

        override fun onDestroy(owner: LifecycleOwner) {
            dispose()
        }

        override fun dispose() {
            unregister?.invoke()
            unregister = null
        }

        override fun getValue(thisRef: Any?, property: KProperty<*>): T {
            return _value.value
        }

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            if (currentValue != value) {
                updateValue(value)
                // 同步写入 SP（向后兼容：AppConfig/MainViewModel 等仍直接读 SP）
                when (value) {
                    is String? -> if (sync) appCtx.putPrefStringSync(key, value) else appCtx.putPrefString(key, value)
                    is Int -> appCtx.putPrefInt(key, value)
                    is Boolean -> appCtx.putPrefBoolean(key, value)
                    is Long -> appCtx.putPrefLong(key, value)
                    is Float -> appCtx.putPrefFloat(key, value)
                }
                // 异步串行写入 DataStore；runBlocking 会把整文件重写 + fsync
                // 挂在调用线程（通常是主线程的点击回调）上，造成明显掉帧
                dsWriteScope.launch {
                    runCatching {
                        when (value) {
                            is String? -> DsSync.putString(key, value)
                            is Int -> DsSync.putInt(key, value)
                            is Boolean -> DsSync.putBoolean(key, value)
                            is Long -> DsSync.putLong(key, value)
                            is Float -> DsSync.putFloat(key, value)
                        }
                    }
                }
                onValueChange?.invoke(value)
            }
        }

        /** SharedPreferences dual-write mirror — non-blocking, suitable for object init. */
        @Suppress("UNCHECKED_CAST")
        private fun readFromSpFast(): T {
            return when {
                defaultValue is String || defaultValue == null ->
                    (appCtx.getPrefString(key, defaultValue as String?) ?: defaultValue) as T
                defaultValue is Int ->
                    appCtx.getPrefInt(key, defaultValue) as T
                defaultValue is Boolean ->
                    appCtx.getPrefBoolean(key, defaultValue) as T
                defaultValue is Long ->
                    appCtx.getPrefLong(key, defaultValue) as T
                defaultValue is Float ->
                    appCtx.getPrefFloat(key, defaultValue) as T
                else -> defaultValue
            }
        }

        private fun updateValue(value: T) {
            currentValue = value
            Snapshot.withMutableSnapshot {
                _value.value = value
            }
        }

        @Suppress("UNCHECKED_CAST")
        private fun readFromDataStore(prefs: Preferences): T? {
            return readPreferenceValue(prefs, key, defaultValue)
        }
    }
}

@Suppress("UNCHECKED_CAST")
internal fun <T> readPreferenceValue(prefs: Preferences, key: String, defaultValue: T): T? {
    val strVal = runCatching { prefs[stringPreferencesKey(key)] }.getOrNull()
    return when {
        defaultValue is String || defaultValue == null -> strVal as T?
        defaultValue is Int ->
            (runCatching { prefs[intPreferencesKey(key)] }.getOrNull()
                ?: strVal?.toIntOrNull()) as T?
        defaultValue is Boolean ->
            (runCatching { prefs[booleanPreferencesKey(key)] }.getOrNull()
                ?: strVal?.toBooleanStrictOrNull()) as T?
        defaultValue is Long ->
            (runCatching { prefs[longPreferencesKey(key)] }.getOrNull()
                ?: strVal?.toLongOrNull()) as T?
        defaultValue is Float ->
            (runCatching { prefs[floatPreferencesKey(key)] }.getOrNull()
                ?: strVal?.toFloatOrNull()) as T?
        else -> null
    }
}

fun <T> prefStateDelegate(
    key: String,
    defaultValue: T,
    lifecycleOwner: LifecycleOwner? = null,
    sync: Boolean = false,
    onValueChange: ((T) -> Unit)? = null
): PrefStateDelegate<T> {
    val delegate = prefDelegate(key, defaultValue, lifecycleOwner, sync, onValueChange)
    return PrefStateDelegate(delegate)
}

