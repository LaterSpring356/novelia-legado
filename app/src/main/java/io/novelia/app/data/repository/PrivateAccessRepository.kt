package io.novelia.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import io.novelia.app.data.local.preferences.LocalPreferencesKeys
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.domain.gateway.PrivateAccessGateway
import io.novelia.app.domain.model.PrivateAccessState
import io.novelia.app.domain.model.PrivateBiometricStatus
import io.novelia.app.domain.model.PrivateUnlockScope
import io.novelia.app.domain.model.PrivateUnlockTarget
import io.novelia.app.domain.model.settings.PrivateAccessSettings
import io.novelia.app.help.security.BiometricUnlockLauncher
import io.novelia.app.help.security.PrivatePasswordCipher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 私密内容解锁状态宿主。（上游 7b1e90e02a；总开关默认关闭随 45d5f51d19）
 *
 * 解锁状态只放在进程内存里（[unlockedFlow] 与按目标的授权集合）：进程重启即回到锁定态，
 * 符合"一次启动验证一次"的约定，不做超时、不做切后台重锁。
 *
 * 与上游的差异：上游用 AppConfigStore 做设置的同步快照读；本仓没有该基建，
 * 这里用应用级协程把「设置 + 信封」收进 @Volatile 内存快照，供同步路径
 * （[isGrantedNow]、[readSettings]、生物信封快照）使用；校验等挂起路径仍走 flow 读盘，
 * 避免快照冷启动窗口期误判。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PrivateAccessRepository(
    context: Context,
    private val localPreferences: LocalPreferencesRepository,
) : PrivateAccessGateway {

    private val appContext = context.applicationContext

    /** 快照收集域：与单例同生命周期（app 进程），角色等同上游 AppConfigStore 的内存层 */
    private val snapshotScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * 同步快照：设置与信封。
     *
     * 初始值刻意取「功能开着、什么都没解锁」的保守组合（fail-closed）：
     * 冷启动到 DataStore 首次发射之间的窗口里，[isGrantedNow] 会把私密书判成未获准——
     * AI 工具等同步路径宁可多拦一次（稍后自动放行），也不能因默认 enabled=false
     * 把窗口期当成"功能全关"而放行真实内容。生物信封快照初值 null 同理只会
     * 退回手输密码，不会误放行。
     */
    @Volatile
    private var cachedSettings = PrivateAccessSettings(enabled = true)

    @Volatile
    private var cachedEnvelope: Pair<String, String>? = null

    private val unlockedFlow = MutableStateFlow(false)

    /** 「启动应用时验证」这道门槛是否已过。与进程级解锁分开：它不授权任何内容 */
    private val appStartVerifiedFlow = MutableStateFlow(false)

    /** 仅"每次验证"频率下使用：刚验证过的那一个书籍 / 分组 */
    private val grantedBookUrlsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val grantedGroupIdsFlow = MutableStateFlow<Set<Long>>(emptySet())

    private val biometricStatusFlow = MutableStateFlow(
        BiometricUnlockLauncher.detectStatus(appContext)
    )

    private val saltFlow = localPreferences
        .getPreference(LocalPreferencesKeys.PRIVATE_PASSWORD_SALT, "")

    private val verifierFlow = localPreferences
        .getPreference(LocalPreferencesKeys.PRIVATE_PASSWORD_VERIFIER, "")

    private val hasPasswordFlow = combine(saltFlow, verifierFlow) { salt, verifier ->
        salt.isNotEmpty() && verifier.isNotEmpty()
    }.distinctUntilChanged()

    private val biometricEnabledFlow = localPreferences
        .getPreference(LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENABLED, false)
        .distinctUntilChanged()

    private val enabledFlow = localPreferences
        .getPreference(LocalPreferencesKeys.PRIVATE_ENABLED, false)
        .distinctUntilChanged()

    private val backgroundGraceFlow = localPreferences
        .getPreference(LocalPreferencesKeys.PRIVATE_BACKGROUND_GRACE_SECONDS, 0)
        .distinctUntilChanged()

    private val verifyOnEnterGroupFlow = localPreferences
        .getPreference(LocalPreferencesKeys.PRIVATE_VERIFY_ON_ENTER_GROUP, true)
        .distinctUntilChanged()

    private val verifyOnOpenBookFlow = localPreferences
        .getPreference(LocalPreferencesKeys.PRIVATE_VERIFY_ON_OPEN_BOOK, true)
        .distinctUntilChanged()

    private val verifyOnAppStartFlow = localPreferences
        .getPreference(LocalPreferencesKeys.PRIVATE_VERIFY_ON_APP_START, false)
        .distinctUntilChanged()

    private val unlockScopeFlow = localPreferences
        .getPreference(
            LocalPreferencesKeys.PRIVATE_UNLOCK_SCOPE,
            PrivateUnlockScope.AppSession.name
        )
        .map { stored ->
            PrivateUnlockScope.entries.firstOrNull { it.name == stored }
                ?: PrivateUnlockScope.AppSession
        }
        .distinctUntilChanged()

    init {
        // 同步快照：设置与信封。冷启动窗口内快照是保守默认值（功能关、无信封），
        // 挂起路径不依赖它，不会因此放行或误锁。
        snapshotScope.launch {
            combine(
                verifyOnEnterGroupFlow,
                verifyOnOpenBookFlow,
                verifyOnAppStartFlow,
                unlockScopeFlow,
                enabledFlow,
            ) { enter, open, start, scope, enabled ->
                PrivateAccessSettings(
                    verifyOnEnterGroup = enter,
                    verifyOnOpenBook = open,
                    verifyOnAppStart = start,
                    unlockScope = scope,
                    enabled = enabled,
                )
            }.combine(backgroundGraceFlow) { settings, grace ->
                settings.copy(backgroundGraceSeconds = grace)
            }.collect { cachedSettings = it }
        }
        snapshotScope.launch {
            combine(
                localPreferences.getPreference(LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENVELOPE, ""),
                localPreferences.getPreference(LocalPreferencesKeys.PRIVATE_BIOMETRIC_IV, ""),
            ) { ciphertext, iv ->
                if (ciphertext.isBlank() || iv.isBlank()) null else ciphertext to iv
            }.collect { cachedEnvelope = it }
        }
    }

    override val settings: Flow<PrivateAccessSettings> = combine(
        verifyOnEnterGroupFlow,
        verifyOnOpenBookFlow,
        verifyOnAppStartFlow,
        unlockScopeFlow,
        enabledFlow
    ) { verifyOnEnterGroup, verifyOnOpenBook, verifyOnAppStart, unlockScope, enabled ->
        PrivateAccessSettings(
            verifyOnEnterGroup = verifyOnEnterGroup,
            verifyOnOpenBook = verifyOnOpenBook,
            verifyOnAppStart = verifyOnAppStart,
            unlockScope = unlockScope,
            enabled = enabled
        )
    }.combine(backgroundGraceFlow) { settings, graceSeconds ->
        settings.copy(backgroundGraceSeconds = graceSeconds)
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    override suspend fun updateSettings(transform: (PrivateAccessSettings) -> PrivateAccessSettings) {
        // 必须读 flow 而不是内存快照：冷启动窗口内快照是保守默认值，
        // 拿它当基线会把用户的真实设置覆写掉。
        val current = settings.first()
        val next = transform(current)
        if (next == current) return
        val values = mutableMapOf<Preferences.Key<*>, Any?>()
        values[LocalPreferencesKeys.PRIVATE_VERIFY_ON_ENTER_GROUP] = next.verifyOnEnterGroup
        values[LocalPreferencesKeys.PRIVATE_VERIFY_ON_OPEN_BOOK] = next.verifyOnOpenBook
        values[LocalPreferencesKeys.PRIVATE_VERIFY_ON_APP_START] = next.verifyOnAppStart
        values[LocalPreferencesKeys.PRIVATE_UNLOCK_SCOPE] = next.unlockScope.name
        values[LocalPreferencesKeys.PRIVATE_ENABLED] = next.enabled
        values[LocalPreferencesKeys.PRIVATE_BACKGROUND_GRACE_SECONDS] = next.backgroundGraceSeconds
        localPreferences.updatePreferences(values)
    }

    override suspend fun setPassword(password: String?) {
        val normalized = password.orEmpty()
        val currentSalt = saltFlow.first()
        val currentVerifier = verifierFlow.first()
        val values = mutableMapOf<Preferences.Key<*>, Any?>()
        when {
            normalized.isEmpty() -> {
                // 清掉密码就把派生凭据一起清掉，不留半套状态
                values[LocalPreferencesKeys.PRIVATE_PASSWORD_SALT] = ""
                values[LocalPreferencesKeys.PRIVATE_PASSWORD_VERIFIER] = ""
                values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENVELOPE] = ""
                values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_IV] = ""
                values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENABLED] = false
            }

            else -> {
                val salt = PrivatePasswordCipher.generateSalt()
                values[LocalPreferencesKeys.PRIVATE_PASSWORD_SALT] = salt
                values[LocalPreferencesKeys.PRIVATE_PASSWORD_VERIFIER] =
                    PrivatePasswordCipher.deriveVerifier(normalized, salt).orEmpty()
                if (currentSalt.isEmpty() || currentVerifier.isEmpty() || !PrivatePasswordCipher.verify(
                        normalized, currentSalt, currentVerifier
                    )
                ) {
                    // 新设或换了密码：旧信封已失效，如实关掉生物快捷，交给用户重新开启
                    values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENVELOPE] = ""
                    values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_IV] = ""
                    values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENABLED] = false
                }
            }
        }
        localPreferences.updatePreferences(values)
    }

    override val state: Flow<PrivateAccessState> = combine(
        unlockedFlow,
        hasPasswordFlow,
        biometricStatusFlow,
        biometricEnabledFlow,
        grantedBookUrlsFlow
    ) { unlocked, hasPassword, status, biometricEnabled, grantedBookUrls ->
        AccessSnapshot(unlocked, hasPassword, status, biometricEnabled, grantedBookUrls)
    }.combine(grantedGroupIdsFlow) { snapshot, grantedGroupIds ->
        PrivateAccessState(
            isUnlocked = snapshot.isUnlocked,
            hasPassword = snapshot.hasPassword,
            biometricStatus = snapshot.biometricStatus,
            biometricEnabled = snapshot.biometricEnabled,
            grantedBookUrls = snapshot.grantedBookUrls,
            grantedGroupIds = grantedGroupIds
        )
    }.combine(appStartVerifiedFlow) { state, appStartVerified ->
        state.copy(isAppStartVerified = appStartVerified)
    }.combine(enabledFlow) { state, enabled ->
        // 总开关必须接进 state：所有"要不要验证/要不要脱敏"的判定都读 state.isTargetGranted，
        // 只把它放进 settings 的话，开关对验证与脱敏完全不起作用
        state.copy(isEnabled = enabled)
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    private data class AccessSnapshot(
        val isUnlocked: Boolean,
        val hasPassword: Boolean,
        val biometricStatus: PrivateBiometricStatus,
        val biometricEnabled: Boolean,
        val grantedBookUrls: Set<String>,
    )

    /** 校验 + 授权必须串行：并发两次验证不能出现"其中一次白验" */
    private val unlockMutex = Mutex()

    override suspend fun verifyPasswordOnly(password: String): Boolean =
        withContext(Dispatchers.Default) { checkPassword(password) }

    /** 校验密码本身。不碰任何授权状态——授权由 [verifyPassword] 决定 */
    private suspend fun checkPassword(password: String): Boolean {
        if (password.isEmpty()) return false
        val salt = saltFlow.first()
        val verifier = verifierFlow.first()
        return PrivatePasswordCipher.verify(password, salt, verifier)
    }

    override suspend fun verifyPassword(
        password: String,
        target: PrivateUnlockTarget?,
    ): Boolean = withContext(Dispatchers.Default) {
        if (!checkPassword(password)) return@withContext false

        // 授权频率读 flow：冷启动窗口内快照还是保守默认值，
        // 会把"每次验证"用户误升成进程级解锁。
        unlockMutex.withLock {
            when {
                // 进程级 / 到后台为止：任意一次验证通过即放行全部私密内容
                // （两者的差别只在"什么时候失效"，见 onAppBackground）
                settings.first().unlockScope != PrivateUnlockScope.EveryTime ->
                    unlockedFlow.value = true

                // 启动验证（target == null）只是"进入应用"的门槛，不是对内容的授权：
                // 记一笔"过了门槛"即可。否则"每次都要验证"的用户过一次启动验证
                // 就再也不被问，分组与单书验证会形同虚设。
                target == null -> appStartVerifiedFlow.value = true

                else -> when (target) {
                    is PrivateUnlockTarget.Book ->
                        grantedBookUrlsFlow.value = grantedBookUrlsFlow.value + target.bookUrl

                    is PrivateUnlockTarget.Group ->
                        grantedGroupIdsFlow.value = grantedGroupIdsFlow.value + target.groupId
                }
            }
        }
        true
    }

    override fun isGrantedNow(bookUrl: String, group: Long): Boolean = PrivateAccessState(
        isUnlocked = unlockedFlow.value,
        grantedBookUrls = grantedBookUrlsFlow.value,
        grantedGroupIds = grantedGroupIdsFlow.value,
        // 读内存快照而不是 flow：这个函数是同步的（AI 工具等同步路径要用）
        isEnabled = cachedSettings.enabled,
    ).isTargetGranted(bookUrl, group)

    override fun revoke(target: PrivateUnlockTarget) {
        // 只有"每次验证"才需要撤销；进程级解锁时撤销没有意义。
        // 读快照：冷启动窗口内授权集合本来就是空的，no-op 即正确结果。
        if (readSettings().unlockScope != PrivateUnlockScope.EveryTime) return
        when (target) {
            is PrivateUnlockTarget.Book ->
                grantedBookUrlsFlow.value = grantedBookUrlsFlow.value - target.bookUrl

            is PrivateUnlockTarget.Group ->
                grantedGroupIdsFlow.value = grantedGroupIdsFlow.value - target.groupId
        }
    }

    override suspend fun disableBiometricShortcut() = withContext(Dispatchers.Default) {
        val values = mutableMapOf<Preferences.Key<*>, Any?>()
        values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENABLED] = false
        values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENVELOPE] = ""
        values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_IV] = ""
        localPreferences.updatePreferences(values)
    }

    override suspend fun storeBiometricEnvelope(ciphertext: String, iv: String): Boolean =
        withContext(Dispatchers.Default) {
            if (ciphertext.isBlank() || iv.isBlank()) return@withContext false
            val status = BiometricUnlockLauncher.detectStatus(appContext)
            biometricStatusFlow.value = status
            if (status != PrivateBiometricStatus.Available) return@withContext false
            val values = mutableMapOf<Preferences.Key<*>, Any?>()
            values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENVELOPE] = ciphertext
            values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_IV] = iv
            values[LocalPreferencesKeys.PRIVATE_BIOMETRIC_ENABLED] = true
            localPreferences.updatePreferences(values)
            true
        }

    override fun biometricEnvelopeSnapshot(): Pair<String, String>? = cachedEnvelope

    override fun refreshBiometricStatus() {
        biometricStatusFlow.value = BiometricUnlockLauncher.detectStatus(appContext)
    }

    override fun onAppBackground() {
        // 只有"到后台为止"这种频率需要在这里失效；其它频率下切后台不该有任何影响。
        // 读快照：冷启动窗口（亚秒级）内应用不可能已经历前后台切换，no-op 安全。
        if (readSettings().unlockScope != PrivateUnlockScope.UntilBackground) return
        lock()
    }

    override fun lock() {
        unlockedFlow.value = false
        // 主动回到锁定态同理要重新过启动门槛，否则"锁了却还留在应用里"
        appStartVerifiedFlow.value = false
        grantedBookUrlsFlow.value = emptySet()
        grantedGroupIdsFlow.value = emptySet()
    }

    private fun readSettings(): PrivateAccessSettings = cachedSettings
}
