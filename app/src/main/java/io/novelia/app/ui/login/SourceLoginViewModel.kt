package io.novelia.app.ui.login

import android.app.Application
import android.webkit.CookieManager
import androidx.lifecycle.viewModelScope
import com.script.rhino.runScriptWithContext
import io.novelia.app.R
import io.novelia.app.base.BaseViewModel
import io.novelia.app.constant.AppLog
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.BaseSource
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.rule.RowUi
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.help.http.CookieStore
import io.novelia.app.utils.GSON
import io.novelia.app.utils.NetworkUtils
import io.novelia.app.utils.fromJsonArray
import io.novelia.app.utils.isAbsUrl
import io.novelia.app.utils.isTrue
import io.novelia.app.utils.toastOnUi
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SourceLoginViewModel(application: Application) : BaseViewModel(application) {

    private val _uiState = MutableStateFlow(SourceLoginUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<SourceLoginEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    var source: BaseSource? = null
        private set
    var headerMap: Map<String, String> = emptyMap()
    var book: Book? = null
    var bookType: Int = 0
    var chapter: BookChapter? = null

    /**
     * Kept mutable for the legacy dialog/web fragment. New Compose code must go through intents.
     */
    var loginInfo: MutableMap<String, String> = mutableMapOf()

    private var rows: List<RowUi> = emptyList()
    private var hasChanges = false
    private var submitted = false
    private var initializationStarted = false
    private var lastActionTime = 0L
    private var jsExtensions: SourceLoginJsExtensions? = null

    internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    internal var sourceLoader: suspend (SourceLoginIntent.Initialize) -> BaseSource? = {
        loadSource(it)
    }
    internal var headerLoader: suspend (BaseSource) -> Map<String, String> = { loaded ->
        withContext(ioDispatcher) {
            runScriptWithContext { loaded.getHeaderMap(true) }
        }
    }
    internal var loginRunner: suspend (BaseSource) -> Unit = { loaded ->
        withContext(ioDispatcher) {
            runScriptWithContext { loaded.login() }
        }
    }

    fun onIntent(intent: SourceLoginIntent) {
        when (intent) {
            is SourceLoginIntent.Initialize -> initialize(intent)
            is SourceLoginIntent.ValueChanged -> {
                hasChanges = true
                _uiState.update {
                    it.copy(values = (it.values + (intent.key to intent.value)).toImmutableMap())
                }
            }

            is SourceLoginIntent.ValueCommitted -> commitTextValue(intent.key)
            is SourceLoginIntent.SelectValueChanged -> selectValueChanged(intent.key, intent.value)
            is SourceLoginIntent.RunAction -> runAction(intent.key, intent.longClick)
            is SourceLoginIntent.WebProgressChanged ->
                _uiState.update { it.copy(webProgress = intent.progress) }

            is SourceLoginIntent.WebPageStarted -> saveCookie(intent.url)
            is SourceLoginIntent.WebPageFinished -> {
                saveCookie(intent.url)
                if (_uiState.value.checkingCookie) {
                    _effects.tryEmit(SourceLoginEffect.Finish)
                }
            }

            SourceLoginIntent.Confirm -> confirm()
            SourceLoginIntent.ShowLoginHeader -> {
                val header = source?.getLoginHeader().orEmpty()
                _uiState.update { it.copy(activeSheet = SourceLoginSheet.LoginHeader(header)) }
            }

            SourceLoginIntent.DeleteLoginHeader -> source?.removeLoginHeader()
            SourceLoginIntent.ShowLog ->
                _uiState.update { it.copy(activeSheet = SourceLoginSheet.Log) }

            is SourceLoginIntent.CopyLoginHeader ->
                _effects.tryEmit(SourceLoginEffect.CopyText(intent.content))

            SourceLoginIntent.DismissSheet ->
                _uiState.update {
                    it.copy(
                        activeSheet = if (it.mode == SourceLoginMode.Form) {
                            SourceLoginSheet.Form
                        } else {
                            null
                        }
                    )
                }

            SourceLoginIntent.Back -> finish(saveDraft = true)
        }
    }

    /**
     * Legacy Android Intent entry point kept for old external callers during migration.
     *
     * This intentionally uses the fully-qualified Android Intent type to keep it distinct from
     * the MVI [SourceLoginIntent] used by Compose.
     */
    fun initData(
        intent: android.content.Intent,
        success: (source: BaseSource) -> Unit,
        error: () -> Unit,
    ) {
        val sourceKey = intent.getStringExtra("key")
        val type = when (intent.getStringExtra("type")) {
            "httpTts" -> SourceLoginType.HttpTts
            else -> null
        }
        bookType = intent.getIntExtra("bookType", 0)
        if (sourceKey == null || type == null) {
            _effects.tryEmit(
                SourceLoginEffect.ShowMessage(
                    getApplication<Application>().getString(R.string.ui_msg_tts_engine_not_found)
                )
            )
            error.invoke()
            AppLog.put("登录 UI 初始化失败\n没有参数", null, true)
            return
        }
        initialize(
            SourceLoginIntent.Initialize(
                sourceType = type,
                sourceKey = sourceKey,
                bookUrl = intent.getStringExtra("bookUrl"),
                bookType = bookType,
            ),
            onSourceLoaded = success,
            onFailure = error,
        )
    }

    fun attachJsExtensions(extensions: SourceLoginJsExtensions) {
        jsExtensions = extensions
    }

    fun updateFromJs(data: Map<String, Any?>?) {
        viewModelScope.launch {
            hasChanges = true
            if (data == null) {
                loginInfo = rows
                    .filter { it.type != RowUi.Type.button }
                    .associate { it.name to it.defaultValue() }
                    .toMutableMap()
            } else {
                data.forEach { (key, value) ->
                    val row = rows.firstOrNull { it.name == key }
                    when {
                        row == null -> loginInfo[key] = value?.toString().orEmpty()
                        row.type == RowUi.Type.button -> Unit
                        else -> loginInfo[key] = value?.toString() ?: row.defaultValue()
                    }
                }
            }
            _uiState.update { it.copy(values = loginInfo.toImmutableMap()) }
        }
    }

    fun rebuildFromJs(deltaUp: Boolean = false) {
        hasChanges = true
        viewModelScope.launch { buildForm(deltaUp) }
    }

    private fun initialize(
        intent: SourceLoginIntent.Initialize,
        onSourceLoaded: ((BaseSource) -> Unit)? = null,
        onFailure: (() -> Unit)? = null,
    ) {
        if (initializationStarted) {
            source?.let { onSourceLoaded?.invoke(it) }
            return
        }
        initializationStarted = true
        bookType = intent.bookType
        viewModelScope.launch {
            runCatching {
                withContext(ioDispatcher) { sourceLoader(intent) }
            }.onSuccess { loaded ->
                if (loaded == null) {
                    _uiState.update { it.copy(loading = false, activeSheet = null) }
                    onSourceLoaded?.let {
                        getApplication<Application>().toastOnUi(
                            R.string.ui_msg_tts_engine_not_found
                        )
                    }
                    _effects.tryEmit(
                        SourceLoginEffect.ShowMessage(
                            getApplication<Application>().getString(R.string.ui_msg_tts_engine_not_found)
                        )
                    )
                    _effects.tryEmit(SourceLoginEffect.Finish)
                    return@onSuccess
                }
                source = loaded
                loginInfo = withContext(ioDispatcher) { loaded.getLoginInfoMap() }
                headerMap = headerLoader(loaded)
                val title = getApplication<Application>().getString(
                    R.string.login_source,
                    loaded.getTag(),
                )
                val isWebMode = loaded.loginUi.isNullOrEmpty()
                val webUrl = loaded.loginUrl?.let {
                    NetworkUtils.getAbsoluteURL(loaded.getKey(), it)
                }
                _uiState.update {
                    it.copy(
                        loading = false,
                        title = title,
                        mode = if (isWebMode) SourceLoginMode.Web else SourceLoginMode.Form,
                        webUrl = webUrl,
                        headers = headerMap.toImmutableMap(),
                        values = loginInfo.toImmutableMap(),
                        activeSheet = if (isWebMode) null else SourceLoginSheet.Form,
                    )
                }
                onSourceLoaded?.invoke(loaded)
                if (!isWebMode) {
                    buildForm()
                }
            }.onFailure { error ->
                AppLog.put("登录 UI 初始化失败\n$error", error, true)
                _effects.tryEmit(
                    SourceLoginEffect.ShowMessage(
                        error.localizedMessage
                            ?: getApplication<Application>().getString(R.string.unknown_error)
                    )
                )
                _effects.tryEmit(SourceLoginEffect.Finish)
                onFailure?.invoke()
            }
        }
    }

    private suspend fun loadSource(intent: SourceLoginIntent.Initialize): BaseSource? {
        book = intent.bookUrl?.let { url ->
            appDb.bookDao.getBook(url) ?: appDb.searchBookDao.getSearchBook(url)?.toBook()
        }
        return when (intent.sourceType) {
            SourceLoginType.HttpTts -> {
                val sourceKey = intent.sourceKey
                    ?: throw NoStackTraceException("没有参数")
                appDb.httpTTSDao.get(sourceKey.toLong())
            }
        }
    }

    private suspend fun buildForm(@Suppress("UNUSED_PARAMETER") deltaUp: Boolean = false) {
        val currentSource = source ?: return
        val loginUi = currentSource.loginUi.orEmpty()
        val loginUiJson = when {
            loginUi.startsWith("@js:") -> evaluate(loginUi.substring(4))
            loginUi.startsWith("<js>") -> evaluate(
                loginUi.substring(4, loginUi.lastIndexOf("<"))
            )

            else -> loginUi
        }
        rows = GSON.fromJsonArray<RowUi>(loginUiJson)
            .onFailure { AppLog.put("${currentSource.getTag()} loginUi parse error", it) }
            .getOrNull()
            .orEmpty()
        val resolved = rows.map { row ->
            val options = row.chars?.filterNotNull().orEmpty()
            if (row.type in setOf(RowUi.Type.select, RowUi.Type.toggle) &&
                loginInfo[row.name].isNullOrEmpty()
            ) {
                loginInfo[row.name] = row.default ?: options.firstOrNull().orEmpty()
                hasChanges = true
            }
            row.toUi(resolveTitle(row))
        }
        _uiState.update {
            it.copy(
                rows = resolved.toImmutableList(),
                values = loginInfo.toImmutableMap(),
            )
        }
    }

    private suspend fun resolveTitle(row: RowUi): String {
        val viewName = row.viewName ?: return row.name
        if (viewName.length in 3..19 && viewName.first() == '\'' && viewName.last() == '\'') {
            return viewName.substring(1, viewName.lastIndex)
        }
        return evaluate(viewName).takeUnless { it.isNullOrEmpty() } ?: "null"
    }

    private fun selectValueChanged(key: String, value: String) {
        val row = rows.firstOrNull { it.name == key && it.type == RowUi.Type.select } ?: return
        if (loginInfo[row.name] == value) return
        hasChanges = true
        loginInfo[row.name] = value
        _uiState.update {
            it.copy(values = (it.values + (row.name to value)).toImmutableMap())
        }
        executeAction(row, longClick = false)
    }

    private fun commitTextValue(key: String) {
        val row = rows.firstOrNull { it.name == key && (it.type == RowUi.Type.text || it.type == RowUi.Type.password) } ?: return
        val value = _uiState.value.values[row.name].orEmpty()
        val action = row.action
        if (action == null) {
            commitLoginValue(row.name, value)
            return
        }
        viewModelScope.launch {
            val accepted = evaluate(action).isTrue()
            if (accepted) {
                commitLoginValue(row.name, value)
            } else if (_uiState.value.values[row.name] == value) {
                _uiState.update {
                    it.copy(
                        values = (it.values + (row.name to loginInfo[row.name].orEmpty()))
                            .toImmutableMap()
                    )
                }
            }
        }
    }

    private fun commitLoginValue(key: String, value: String) {
        hasChanges = true
        loginInfo[key] = value
        _uiState.update {
            it.copy(values = (it.values + (key to value)).toImmutableMap())
        }
    }

    private fun runAction(key: String, longClick: Boolean) {
        val row = rows.firstOrNull { it.name == key } ?: return
        when (row.type) {
            RowUi.Type.toggle -> {
                if (!longClick && !acceptClick()) return
                val options = row.chars?.filterNotNull().orEmpty()
                if (options.isEmpty()) return
                val current = loginInfo[row.name].orEmpty()
                val next = options[((options.indexOf(current) + 1).coerceAtLeast(0)) % options.size]
                hasChanges = true
                loginInfo[row.name] = next
                _uiState.update {
                    it.copy(values = (it.values + (row.name to next)).toImmutableMap())
                }
                executeAction(row, longClick)
            }

            RowUi.Type.button -> {
                if (!longClick && !acceptClick()) return
                executeAction(row, longClick)
            }

            RowUi.Type.select -> executeAction(row, longClick)
            else -> Unit
        }
    }

    private fun acceptClick(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastActionTime < 200) return false
        lastActionTime = now
        return true
    }

    private fun executeAction(row: RowUi, longClick: Boolean) {
        val action = row.action ?: return
        if (action.isAbsUrl()) {
            _effects.tryEmit(SourceLoginEffect.OpenExternalUrl(action))
            return
        }
        viewModelScope.launch(ioDispatcher) {
            runCatching {
                val currentSource = source
                    ?: throw NoStackTraceException("书源未初始化")
                runScriptWithContext {
                    currentSource.evalJS("${currentSource.getLoginJs().orEmpty()}\n$action") {
                        put("java", jsExtensions)
                        put("result", currentLoginData().toMutableMap())
                        put("book", book)
                        put("chapter", chapter)
                        put("isLongClick", longClick)
                    }
                }
            }.onFailure {
                AppLog.put("LoginUI Button ${row.name} JavaScript error", it)
            }
        }
    }

    private suspend fun evaluate(script: String): String? = withContext(ioDispatcher) {
        val currentSource = source ?: return@withContext null
        runCatching {
            runScriptWithContext {
                currentSource.evalJS("${currentSource.getLoginJs().orEmpty()}\n$script") {
                    put("result", currentLoginData().toMutableMap())
                    put("book", book)
                    put("chapter", chapter)
                }.toString()
            }
        }.onFailure {
            AppLog.put(
                "${currentSource.getTag()} loginUi err:${it.localizedMessage ?: it}",
                it,
            )
        }.getOrNull()
    }

    private fun confirm() {
        if (_uiState.value.mode == SourceLoginMode.Web) {
            _uiState.update { it.copy(checkingCookie = true) }
            _effects.tryEmit(
                SourceLoginEffect.ShowMessage(
                    getApplication<Application>().getString(R.string.check_host_cookie)
                )
            )
            return
        }
        val currentSource = source
        if (currentSource == null) {
            _effects.tryEmit(SourceLoginEffect.Finish)
            return
        }
        viewModelScope.launch {
            val loginData = currentLoginData()
            if (loginData.isEmpty()) {
                withContext(ioDispatcher) { currentSource.removeLoginInfo() }
                submitted = true
                _effects.tryEmit(SourceLoginEffect.Finish)
                return@launch
            }
            val saved = withContext(ioDispatcher) {
                currentSource.putLoginInfo(GSON.toJson(loginData))
            }
            if (!saved) return@launch
            loginInfo = loginData
            runCatching {
                loginRunner(currentSource)
            }.onSuccess {
                submitted = true
                _effects.tryEmit(
                    SourceLoginEffect.ShowMessage(
                        getApplication<Application>().getString(R.string.success)
                    )
                )
                _effects.tryEmit(SourceLoginEffect.Finish)
            }.onFailure { error ->
                AppLog.put("登录出错\n${error.localizedMessage}", error)
                val reason = error.localizedMessage
                    ?: getApplication<Application>().getString(R.string.unknown_error)
                _effects.tryEmit(
                    SourceLoginEffect.ShowMessage(
                        getApplication<Application>().getString(
                            R.string.ui_msg_login_failed_reason,
                            reason,
                        )
                    )
                )
            }
        }
    }

    private fun finish(saveDraft: Boolean) {
        if (saveDraft && hasChanges && !submitted) {
            source?.let { currentSource ->
                val loginData = currentLoginData()
                if (loginData.isEmpty()) {
                    currentSource.removeLoginInfo()
                } else {
                    currentSource.putLoginInfo(GSON.toJson(loginData))
                }
            }
        }
        _effects.tryEmit(SourceLoginEffect.Finish)
    }

    private fun currentLoginData(): MutableMap<String, String> {
        val loginData = loginInfo.toMutableMap()
        rows.filter { it.type == RowUi.Type.text || it.type == RowUi.Type.password }
            .forEach { row ->
                loginData[row.name] = _uiState.value.values[row.name] ?: row.default.orEmpty()
            }
        return loginData
    }

    private fun saveCookie(url: String) {
        source?.let { currentSource ->
            CookieStore.setCookie(
                currentSource.getKey(),
                CookieManager.getInstance().getCookie(url),
            )
        }
    }

    private fun RowUi.defaultValue(): String = when (type) {
        RowUi.Type.select, RowUi.Type.toggle ->
            default ?: chars?.firstOrNull { it != null }.orEmpty()

        else -> default.orEmpty()
    }
}

private fun RowUi.toUi(title: String): LoginRowUi {
    val style = style()
    val layoutUi = LoginRowLayoutUi(
        flexGrow = style.layout_flexGrow,
        basisPercent = style.layout_flexBasisPercent,
        wrapBefore = style.layout_wrapBefore,
        justify = style.layout_justifySelf,
    )
    return when (type) {
        RowUi.Type.password -> LoginRowUi.Text(
            key = name,
            title = title,
            action = action,
            layout = layoutUi,
            password = true,
        )

        RowUi.Type.select -> LoginRowUi.Select(
            key = name,
            title = title,
            action = action,
            layout = layoutUi,
            options = chars?.filterNotNull().orEmpty().toImmutableList(),
        )

        RowUi.Type.button -> LoginRowUi.Button(
            key = name,
            title = title,
            action = action,
            layout = layoutUi,
        )

        RowUi.Type.toggle -> LoginRowUi.Toggle(
            key = name,
            title = title,
            action = action,
            layout = layoutUi,
            options = chars?.filterNotNull().orEmpty().toImmutableList(),
            valueOnStart = style.layout_justifySelf != "right",
        )

        else -> LoginRowUi.Text(
            key = name,
            title = title,
            action = action,
            layout = layoutUi,
            password = false,
        )
    }
}
