package app.zanfang.stow.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.zanfang.stow.data.AppLockConfig
import app.zanfang.stow.data.ArchiveRetentionPolicy
import app.zanfang.stow.data.ItemStatus
import app.zanfang.stow.data.MutationResult
import app.zanfang.stow.data.PreferencesStore
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.data.StowRepository
import app.zanfang.stow.data.StowSnapshot
import app.zanfang.stow.domain.RemarkFilter
import app.zanfang.stow.ui.MainRoute
import app.zanfang.stow.ui.components.ImageMemoryCache
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 主界面唯一的写入口：
 * - 仓库读写、到期校正、定时刷新、路由消费都在这里；
 * - 界面只负责把状态画出来，并把一次性反馈消费成 Snackbar。
 */
class StowMainViewModel(
    private val repository: StowRepository,
    private val preferencesStore: PreferencesStore
) : ViewModel() {

    val snapshot: StateFlow<StowSnapshot> = repository.snapshot

    val defaultRetention: StateFlow<RetentionPolicy> = preferencesStore.defaultRetentionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RetentionPolicy.HOURS_24)

    /** initial = null 表示还没读到真实持久化值，此时任何清理都不能执行。 */
    val archiveRetention: StateFlow<ArchiveRetentionPolicy?> =
        preferencesStore.archiveRetentionFlow
            .map<ArchiveRetentionPolicy, ArchiveRetentionPolicy?> { it }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val manualNow = MutableStateFlow(System.currentTimeMillis())

    /** 只在界面订阅时走秒表，退到后台自动停。 */
    val nowMillis: StateFlow<Long> = merge(
        manualNow,
        kotlinx.coroutines.flow.flow {
            while (true) {
                delay(60_000L)
                emit(System.currentTimeMillis())
            }
        }
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = Channel<MainEvent>(Channel.BUFFERED)
    val events: Flow<MainEvent> = _events.receiveAsFlow()

    init {
        // 回收策略变化 / 冷启动首次读到真实值后校正（null 期间不清理）
        viewModelScope.launch {
            preferencesStore.archiveRetentionFlow.collect { policy ->
                repository.reconcileExpiredItems(archiveRetentionMillis = policy.durationMillis)
                manualNow.value = System.currentTimeMillis()
            }
        }
        // 前台停留跨到期点或回收点：等到最早的那个时刻再校正
        viewModelScope.launch {
            snapshot.map { it.items }
                .combine(archiveRetention) { items, policy -> items to policy }
                .collectLatest { (items, policy) ->
                    val next = nextEventAt(items, policy) ?: return@collectLatest
                    delay((next - System.currentTimeMillis()).coerceAtLeast(0L) + 150L)
                    repository.reconcileExpiredItems(archiveRetentionMillis = policy?.durationMillis)
                    manualNow.value = System.currentTimeMillis()
                }
        }
    }

    // ---- 界面状态 ----

    fun onResume() {
        viewModelScope.launch {
            val policy = preferencesStore.archiveRetentionFlow.first()
            repository.reconcileExpiredItems(archiveRetentionMillis = policy.durationMillis)
            manualNow.value = System.currentTimeMillis()
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(tab = tab) }
    }

    fun toggleSearch() {
        _uiState.update {
            if (it.searchExpanded) {
                it.copy(searchExpanded = false, searchQuery = "")
            } else {
                it.copy(searchExpanded = true)
            }
        }
    }

    fun updateQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun showOverlay(overlay: MainOverlay?) {
        _uiState.update { it.copy(overlay = overlay) }
    }

    fun dismissOverlay() {
        _uiState.update { it.copy(overlay = null) }
    }

    fun selectActiveFilter(filterKey: String) {
        _uiState.update { it.copy(activeFilterKey = filterKey) }
    }

    fun toggleActiveGrouped() {
        _uiState.update { it.copy(activeGrouped = !it.activeGrouped) }
    }

    fun toggleActiveGroup(key: String) {
        _uiState.update { state ->
            val next = if (key in state.activeCollapsedGroups) {
                state.activeCollapsedGroups - key
            } else {
                state.activeCollapsedGroups + key
            }
            state.copy(activeCollapsedGroups = next)
        }
    }

    fun selectVaultFilter(filterKey: String) {
        _uiState.update { it.copy(vaultFilterKey = filterKey) }
    }

    fun toggleVaultGrouped() {
        _uiState.update { it.copy(vaultGrouped = !it.vaultGrouped) }
    }

    fun toggleVaultGroup(key: String) {
        _uiState.update { state ->
            val next = if (key in state.vaultCollapsedGroups) {
                state.vaultCollapsedGroups - key
            } else {
                state.vaultCollapsedGroups + key
            }
            state.copy(vaultCollapsedGroups = next)
        }
    }

    fun syncActiveFilter(filter: RemarkFilter) {
        val key = filter.toStateKey()
        _uiState.update { if (it.activeFilterKey == key) it else it.copy(activeFilterKey = key) }
    }

    fun syncVaultFilter(filter: RemarkFilter) {
        val key = filter.toStateKey()
        _uiState.update { if (it.vaultFilterKey == key) it else it.copy(vaultFilterKey = key) }
    }

    /**
     * 上锁：关闭所有指向加密条目的浮层，并清空加密区的筛选与分组。
     */
    fun onVaultLocked() {
        ImageMemoryCache.clear()
        val items = repository.snapshot.value.items
        fun isEncryptedItem(id: String?): Boolean =
            id != null && items.any { it.id == id && it.isEncrypted }
        fun isEncryptedFile(name: String?): Boolean =
            name != null && items.any { it.imageFileName == name && it.isEncrypted }

        _uiState.update { state ->
            val overlay = when (val current = state.overlay) {
                is MainOverlay.Composer -> if (current.encrypted) null else current
                is MainOverlay.Detail -> if (isEncryptedItem(current.itemId)) null else current
                is MainOverlay.ConfirmDelete -> if (isEncryptedItem(current.itemId)) null else current
                is MainOverlay.EditRetention -> if (isEncryptedItem(current.itemId)) null else current
                is MainOverlay.EditText -> if (isEncryptedItem(current.itemId)) null else current
                is MainOverlay.Viewer -> if (isEncryptedFile(current.imageFileName)) null else current
                else -> current
            }
            state.copy(
                overlay = overlay,
                vaultFilterKey = "",
                vaultGrouped = false,
                vaultCollapsedGroups = emptySet()
            )
        }
    }

    // ---- 路由 ----

    suspend fun handleRoute(command: PendingRouteCommand) {
        val now = System.currentTimeMillis()
        val policy = preferencesStore.archiveRetentionFlow.first()
        val latest = repository.reconcileExpiredItems(now, policy.durationMillis)
        manualNow.value = now

        when (command.action) {
            MainRoute.ACTION_OPEN_COMPOSER -> {
                _uiState.update {
                    it.copy(tab = MainTab.ACTIVE, overlay = MainOverlay.Composer(encrypted = false))
                }
            }

            MainRoute.ACTION_OPEN_SHORTCUT -> {
                val targetId = command.itemId
                val valid = latest.items.firstOrNull {
                    it.id == targetId &&
                        !it.isEncrypted &&
                        latest.widgetShortcutItemId == targetId &&
                        it.status == ItemStatus.ACTIVE &&
                        !it.isExpiredAt(now)
                }
                if (valid != null) {
                    _uiState.update {
                        it.copy(tab = MainTab.ACTIVE, overlay = MainOverlay.Detail(valid.id))
                    }
                } else {
                    _uiState.update { it.copy(tab = MainTab.ACTIVE, overlay = null) }
                    sendMessage("这条快捷内容已经收走或过期了")
                }
            }

            else -> _uiState.update { it.copy(tab = MainTab.ACTIVE) }
        }
    }

    // ---- 写操作 ----

    fun togglePin(item: StowItem) {
        viewModelScope.launch {
            val result = repository.togglePin(item.id)
            if (result is MutationResult.Failure) sendMessage(result.message)
        }
    }

    fun toggleWidgetShortcut(item: StowItem) {
        viewModelScope.launch {
            val nextId = if (repository.snapshot.value.widgetShortcutItemId == item.id) null else item.id
            when (val result = repository.setWidgetShortcut(nextId)) {
                is MutationResult.Success -> sendMessage(
                    if (nextId != null) "已放到桌面卡片" else "已从桌面卡片移除"
                )

                is MutationResult.Failure -> sendMessage(result.message)
            }
        }
    }

    fun complete(item: StowItem) {
        viewModelScope.launch {
            when (val result = repository.markCompleted(item.id)) {
                is MutationResult.Success -> sendMessage(
                    text = "已收走",
                    actionLabel = "撤销",
                    withHaptic = true,
                    onAction = {
                        val undo = repository.undoComplete(item.id)
                        if (undo is MutationResult.Success && undo.item?.status == ItemStatus.ARCHIVED) {
                            sendMessage("这条已经过期了，继续留在「已收走」")
                        }
                    }
                )

                is MutationResult.Failure -> sendMessage(result.message)
            }
        }
    }

    fun restore(item: StowItem) {
        viewModelScope.launch {
            when (val result = repository.restoreToActive(item.id)) {
                is MutationResult.Success -> sendMessage("已放回待用，重新开始计时")
                is MutationResult.Failure -> sendMessage(result.message)
            }
        }
    }

    fun deletePermanently(item: StowItem) {
        viewModelScope.launch {
            when (val result = repository.deletePermanently(item.id)) {
                is MutationResult.Success -> sendMessage("已删除")
                is MutationResult.Failure -> sendMessage(result.message)
            }
        }
    }

    fun updateRetention(item: StowItem, policy: RetentionPolicy) {
        viewModelScope.launch {
            val result = repository.updateRetention(item.id, policy)
            if (result is MutationResult.Success) {
                sendMessage(
                    if (policy == RetentionPolicy.KEEP) {
                        "已改为一直保留"
                    } else {
                        "已改为保留 ${policy.label}"
                    }
                )
            }
        }
    }

    fun updateItemText(
        itemId: String,
        text: String,
        remark: String,
        useRawTextAsCopyTarget: Boolean
    ) {
        viewModelScope.launch {
            val result = repository.updateItemText(
                itemId = itemId,
                newRawText = text,
                useRawTextAsCopyTarget = useRawTextAsCopyTarget,
                remark = remark,
                updateRemark = true
            )
            if (result is MutationResult.Failure) sendMessage(result.message)
        }
    }

    fun setDefaultRetention(policy: RetentionPolicy) {
        viewModelScope.launch { preferencesStore.setDefaultRetention(policy) }
    }

    fun setArchiveRetention(policy: ArchiveRetentionPolicy) {
        viewModelScope.launch {
            preferencesStore.setArchiveRetention(policy)
            repository.reconcileExpiredItems(archiveRetentionMillis = policy.durationMillis)
            manualNow.value = System.currentTimeMillis()
            sendMessage(
                if (policy == ArchiveRetentionPolicy.NEVER) {
                    "已改为不自动删除"
                } else {
                    "已收走满 ${policy.label}后将自动彻底删除"
                }
            )
        }
    }

    suspend fun clearEncryptedItems(): Boolean =
        repository.deleteAllEncryptedItems() is MutationResult.Success

    fun reportLockEnabled() = sendMessage("加密暂放区已开启")

    fun reportPasswordUpdated() = sendMessage("密码已更新")

    fun reportQuestionsUpdated() = sendMessage("密保问题已更新")

    fun reportLockDisabled() = sendMessage("加密暂放区已关闭")

    fun reportLocked() = sendMessage("加密暂放区已上锁")

    fun reportPasswordReset() = sendMessage("密码已重置")

    fun reportSaved(encrypted: Boolean) = sendMessage(
        if (encrypted) "已放入加密暂放区" else "已放入待用"
    )

    fun showMessage(text: String) = sendMessage(text)

    fun lockConfigIsValid(config: AppLockConfig): Boolean = config.isValidConfigured

    private fun sendMessage(
        text: String,
        actionLabel: String? = null,
        withHaptic: Boolean = false,
        onAction: (suspend () -> Unit)? = null
    ) {
        _events.trySend(MainEvent.Message(text, actionLabel, withHaptic, onAction))
    }

    private fun nextEventAt(items: List<StowItem>, policy: ArchiveRetentionPolicy?): Long? {
        val nextExpireAt = items
            .asSequence()
            .filter { it.status == ItemStatus.ACTIVE && it.expiresAt != null }
            .mapNotNull { it.expiresAt }
            .minOrNull()
        val nextPurgeAt = items
            .asSequence()
            .mapNotNull { it.purgeAtMillis(policy?.durationMillis) }
            .minOrNull()
        return listOfNotNull(nextExpireAt, nextPurgeAt).minOrNull()
    }
}
