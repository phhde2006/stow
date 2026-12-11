package app.zanfang.stow.ui.state

/** 三个主分区。顺序与顶部切换器一致。 */
enum class MainTab { ACTIVE, ARCHIVE, VAULT }

/** 由微件、快捷方式或冷启动带入的一次性路由指令。 */
data class PendingRouteCommand(
    val id: Long = System.nanoTime(),
    val action: String,
    val itemId: String? = null
)

/**
 * 同一时刻只有一个浮层可见，用类型而不是十几个布尔来表达。
 * itemId 指向的条目在加密区上锁时会被集中清理。
 */
sealed interface MainOverlay {
    data class Composer(val encrypted: Boolean) : MainOverlay
    data object Settings : MainOverlay
    data object SetupLock : MainOverlay
    data object ChangePassword : MainOverlay
    data object ChangeQuestions : MainOverlay
    data object DisableLock : MainOverlay
    data object ArchiveRetention : MainOverlay
    data class Detail(val itemId: String) : MainOverlay
    data class Viewer(val imageFileName: String) : MainOverlay
    data class ConfirmDelete(val itemId: String) : MainOverlay
    data class EditRetention(val itemId: String) : MainOverlay
    data class EditText(val itemId: String) : MainOverlay
}

/** 一次性反馈事件，由界面消费成 Snackbar / 触觉。 */
sealed interface MainEvent {
    data class Message(
        val text: String,
        val actionLabel: String? = null,
        val withHaptic: Boolean = false,
        val onAction: (suspend () -> Unit)? = null
    ) : MainEvent
}

/**
 * 主界面的全部可保存状态。
 * 备注筛选与分组在普通区 / 加密区各自独立，互不交叉。
 */
data class MainUiState(
    val tab: MainTab = MainTab.ACTIVE,
    val searchExpanded: Boolean = false,
    val searchQuery: String = "",
    val overlay: MainOverlay? = null,
    val activeFilterKey: String = "",
    val activeGrouped: Boolean = false,
    val activeCollapsedGroups: Set<String> = emptySet(),
    val vaultFilterKey: String = "",
    val vaultGrouped: Boolean = false,
    val vaultCollapsedGroups: Set<String> = emptySet()
) {
    val query: String get() = searchQuery.trim().lowercase()
}
