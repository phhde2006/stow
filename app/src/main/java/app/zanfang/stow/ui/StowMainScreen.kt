package app.zanfang.stow.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.zanfang.stow.data.AppLockConfig
import app.zanfang.stow.data.AppLockStore
import app.zanfang.stow.data.ArchiveRetentionPolicy
import app.zanfang.stow.data.ItemKind
import app.zanfang.stow.data.PreferencesStore
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.data.StowRepository
import app.zanfang.stow.domain.RemarkOrganizer
import app.zanfang.stow.ui.components.ItemActions
import app.zanfang.stow.ui.components.SegmentedTabBar
import app.zanfang.stow.ui.components.StowTopBar
import app.zanfang.stow.ui.components.ZoomableImageDialog
import app.zanfang.stow.ui.screens.ActiveTabContent
import app.zanfang.stow.ui.screens.ArchiveTabContent
import app.zanfang.stow.ui.screens.VaultTabContent
import app.zanfang.stow.ui.sheets.ArchiveRetentionDialog
import app.zanfang.stow.ui.sheets.ComposerModalSheet
import app.zanfang.stow.ui.sheets.ConfirmDeleteDialog
import app.zanfang.stow.ui.sheets.EditItemSheet
import app.zanfang.stow.ui.sheets.ItemDetailSheet
import app.zanfang.stow.ui.sheets.RetentionDialog
import app.zanfang.stow.ui.sheets.SettingsSheet
import app.zanfang.stow.ui.sheets.lock.ChangePasswordSheet
import app.zanfang.stow.ui.sheets.lock.ChangeSecurityQuestionsSheet
import app.zanfang.stow.ui.sheets.lock.DisableAppLockDialog
import app.zanfang.stow.ui.sheets.lock.SetupAppLockSheet
import app.zanfang.stow.ui.state.MainEvent
import app.zanfang.stow.ui.state.MainOverlay
import app.zanfang.stow.ui.state.MainTab
import app.zanfang.stow.ui.state.PendingRouteCommand
import app.zanfang.stow.ui.state.StowMainViewModel
import app.zanfang.stow.ui.state.deriveActiveSection
import app.zanfang.stow.ui.state.deriveArchiveItems
import app.zanfang.stow.ui.state.deriveVaultSection
import app.zanfang.stow.ui.state.encryptedItemCount
import app.zanfang.stow.ui.state.tabCounts
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.util.ClipboardHelper
import kotlinx.coroutines.launch

/**
 * 组合根：只负责把状态接到界面上，业务写入与副作用都在 StowMainViewModel。
 */
@Composable
fun StowMainScreen(
    repository: StowRepository,
    preferencesStore: PreferencesStore,
    appLockStore: AppLockStore,
    lockConfig: AppLockConfig,
    isVaultUnlocked: Boolean,
    composerDraftViewModel: ComposerDraftViewModel,
    pendingRoute: PendingRouteCommand?,
    onRouteConsumed: (Long) -> Unit,
    onVaultUnlocked: () -> Unit,
    onVaultLocked: () -> Unit
) {
    val viewModel: StowMainViewModel = viewModel(
        factory = viewModelFactory {
            initializer { StowMainViewModel(repository, preferencesStore) }
        }
    )

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalStowColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val ui by viewModel.uiState.collectAsState()
    val snapshot by viewModel.snapshot.collectAsState()
    val defaultRetention by viewModel.defaultRetention.collectAsState()
    val archiveRetentionState by viewModel.archiveRetention.collectAsState()
    val archiveRetention = archiveRetentionState ?: ArchiveRetentionPolicy.DAYS_7
    val nowMillis by viewModel.nowMillis.collectAsState()

    val activeListState = rememberLazyListState()
    val vaultListState = rememberLazyListState()

    val archiveItems = remember(snapshot.items, ui.query, nowMillis, archiveRetentionState) {
        deriveArchiveItems(
            items = snapshot.items,
            query = ui.query,
            nowMillis = nowMillis,
            archiveRetentionMillis = archiveRetentionState?.durationMillis
        )
    }
    val activeSection = remember(snapshot.items, ui.query, nowMillis, ui.activeFilterKey, ui.activeGrouped) {
        deriveActiveSection(
            items = snapshot.items,
            query = ui.query,
            nowMillis = nowMillis,
            filterKey = ui.activeFilterKey,
            grouped = ui.activeGrouped
        )
    }
    val vaultSection = remember(
        snapshot.items,
        ui.query,
        isVaultUnlocked,
        ui.vaultFilterKey,
        ui.vaultGrouped
    ) {
        deriveVaultSection(
            items = snapshot.items,
            query = ui.query,
            isVaultUnlocked = isVaultUnlocked,
            filterKey = ui.vaultFilterKey,
            grouped = ui.vaultGrouped
        )
    }
    val counts = remember(activeSection, archiveItems, vaultSection, isVaultUnlocked) {
        tabCounts(activeSection, archiveItems, vaultSection, isVaultUnlocked)
    }
    val encryptedCount = remember(snapshot.items) { encryptedItemCount(snapshot.items) }

    val normalSuggestedRemarks = remember(snapshot.items) {
        RemarkOrganizer.suggestRemarks(snapshot.items.filter { !it.isEncrypted })
    }
    val vaultSuggestedRemarks = remember(vaultSection.baseItems, isVaultUnlocked) {
        if (!isVaultUnlocked) {
            emptyList()
        } else {
            RemarkOrganizer.suggestRemarks(vaultSection.baseItems)
        }
    }

    // 备注筛选失效（例如条目被收走）时自动回到「全部」
    LaunchedEffect(activeSection.effectiveFilter) {
        viewModel.syncActiveFilter(activeSection.effectiveFilter)
    }
    LaunchedEffect(vaultSection.effectiveFilter, isVaultUnlocked) {
        if (isVaultUnlocked) viewModel.syncVaultFilter(vaultSection.effectiveFilter)
    }

    // 切换筛选、分组或搜索词后回到顶部，避免 LazyColumn 锚点错位
    LaunchedEffect(activeSection.effectiveFilter, ui.activeGrouped, ui.query) {
        activeListState.scrollToItem(0)
    }
    LaunchedEffect(vaultSection.effectiveFilter, ui.vaultGrouped, ui.query, isVaultUnlocked) {
        if (isVaultUnlocked) vaultListState.scrollToItem(0)
    }

    // 一次性反馈
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is MainEvent.Message -> {
                    if (event.withHaptic) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = event.text,
                        actionLabel = event.actionLabel,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        event.onAction?.invoke()
                    }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(pendingRoute?.id) {
        val command = pendingRoute ?: return@LaunchedEffect
        viewModel.handleRoute(command)
        onRouteConsumed(command.id)
    }

    // 上锁：先清浮层与筛选，再按需重置草稿
    LaunchedEffect(isVaultUnlocked) {
        if (!isVaultUnlocked) {
            val wasEncryptedComposer = (ui.overlay as? MainOverlay.Composer)?.encrypted == true
            viewModel.onVaultLocked()
            if (wasEncryptedComposer) composerDraftViewModel.resetDraft(defaultRetention)
        }
    }

    val copyItem = remember(context, haptic, viewModel) {
        { item: app.zanfang.stow.data.StowItem ->
            val toCopy = item.copyableText()
            if (toCopy != null) {
                val fallback = ClipboardHelper.copyText(
                    context = context,
                    label = item.kind.label,
                    text = toCopy,
                    isSensitive = item.kind == ItemKind.PICKUP_CODE
                )
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (fallback) viewModel.showMessage("已复制")
            }
        }
    }

    val actions = remember(viewModel, copyItem) {
        ItemActions(
            openDetail = { viewModel.showOverlay(MainOverlay.Detail(it.id)) },
            copy = copyItem,
            viewImage = { item ->
                item.imageFileName?.let { viewModel.showOverlay(MainOverlay.Viewer(it)) }
            },
            complete = { viewModel.complete(it) },
            togglePin = { viewModel.togglePin(it) },
            toggleWidgetShortcut = { viewModel.toggleWidgetShortcut(it) },
            changeRetention = { viewModel.showOverlay(MainOverlay.EditRetention(it.id)) },
            editText = { viewModel.showOverlay(MainOverlay.EditText(it.id)) },
            requestDelete = { viewModel.showOverlay(MainOverlay.ConfirmDelete(it.id)) },
            restore = { viewModel.restore(it) },
            openComposer = { viewModel.showOverlay(MainOverlay.Composer(encrypted = false)) }
        )
    }

    fun openComposer(encrypted: Boolean) {
        if (encrypted) composerDraftViewModel.resetDraft(RetentionPolicy.KEEP)
        viewModel.showOverlay(MainOverlay.Composer(encrypted))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
        containerColor = colors.canvasBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (!snapshot.isReadOnly) {
                when {
                    ui.tab == MainTab.ACTIVE -> {
                        ExtendedFloatingActionButton(
                            onClick = { openComposer(encrypted = false) },
                            shape = StowShape.fieldShape,
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            text = { Text("暂放", style = MaterialTheme.typography.titleMedium) }
                        )
                    }

                    ui.tab == MainTab.VAULT && lockConfig.isValidConfigured && isVaultUnlocked -> {
                        ExtendedFloatingActionButton(
                            onClick = { openComposer(encrypted = true) },
                            shape = StowShape.fieldShape,
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            text = { Text("加密暂放", style = MaterialTheme.typography.titleMedium) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            StowTopBar(
                title = "暂放",
                searchExpanded = ui.searchExpanded,
                query = ui.searchQuery,
                onToggleSearch = viewModel::toggleSearch,
                onQueryChange = viewModel::updateQuery,
                onSettingsClick = { viewModel.showOverlay(MainOverlay.Settings) }
            )

            val health = snapshot.health
            if (health is app.zanfang.stow.data.StoreHealth.CorruptedReadOnly) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = StowShape.fieldShape,
                    color = colors.dangerContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = health.reason,
                        color = colors.dangerTint,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            SegmentedTabBar(
                selectedTab = ui.tab,
                activeCount = counts.active,
                archiveCount = counts.archive,
                vaultCount = counts.vault,
                isVaultUnlocked = isVaultUnlocked,
                onSelect = viewModel::selectTab
            )

            Spacer(modifier = Modifier.height(12.dp))

            when (ui.tab) {
                MainTab.ACTIVE -> ActiveTabContent(
                    section = activeSection,
                    query = ui.query,
                    isGrouped = ui.activeGrouped,
                    collapsedGroups = ui.activeCollapsedGroups,
                    nowMillis = nowMillis,
                    widgetShortcutId = snapshot.widgetShortcutItemId,
                    listState = activeListState,
                    actions = actions,
                    attachmentFile = { repository.attachmentFile(it.imageFileName) },
                    onSelectFilter = { viewModel.selectActiveFilter(it.toStateKey()) },
                    onToggleGrouped = viewModel::toggleActiveGrouped,
                    onToggleGroup = viewModel::toggleActiveGroup,
                    onClearFilter = { viewModel.selectActiveFilter("") },
                    onCreate = { openComposer(encrypted = false) }
                )

                MainTab.ARCHIVE -> ArchiveTabContent(
                    items = archiveItems,
                    query = ui.query,
                    archiveRetention = archiveRetention,
                    nowMillis = nowMillis,
                    attachmentFile = { repository.attachmentFile(it.imageFileName) },
                    onOpenDetail = { actions.openDetail(it) },
                    onViewImage = { item ->
                        item.imageFileName?.let { viewModel.showOverlay(MainOverlay.Viewer(it)) }
                    },
                    onRestore = { actions.restore(it) },
                    onRequestDelete = { actions.requestDelete(it) },
                    onAdjustRetention = { viewModel.showOverlay(MainOverlay.ArchiveRetention) },
                    onCreate = { openComposer(encrypted = false) }
                )

                MainTab.VAULT -> VaultTabContent(
                    section = vaultSection,
                    query = ui.query,
                    isGrouped = ui.vaultGrouped,
                    collapsedGroups = ui.vaultCollapsedGroups,
                    nowMillis = nowMillis,
                    isVaultUnlocked = isVaultUnlocked,
                    isConfigured = lockConfig.isValidConfigured,
                    lockConfig = lockConfig,
                    appLockStore = appLockStore,
                    listState = vaultListState,
                    actions = actions,
                    attachmentFile = { repository.attachmentFile(it.imageFileName) },
                    onSelectFilter = { viewModel.selectVaultFilter(it.toStateKey()) },
                    onToggleGrouped = viewModel::toggleVaultGrouped,
                    onToggleGroup = viewModel::toggleVaultGroup,
                    onClearFilter = { viewModel.selectVaultFilter("") },
                    onSetupLock = { viewModel.showOverlay(MainOverlay.SetupLock) },
                    onUnlocked = onVaultUnlocked,
                    onPasswordReset = {
                        onVaultUnlocked()
                        viewModel.reportPasswordReset()
                    },
                    onLockNow = {
                        onVaultLocked()
                        viewModel.reportLocked()
                    },
                    onCreate = { openComposer(encrypted = true) }
                )
            }
        }
    }

    when (val overlay = ui.overlay) {
        null -> Unit

        is MainOverlay.Composer -> {
            if (!overlay.encrypted || isVaultUnlocked) {
                ComposerModalSheet(
                    draftViewModel = composerDraftViewModel,
                    defaultRetention = if (overlay.encrypted) RetentionPolicy.KEEP else defaultRetention,
                    isEncrypted = overlay.encrypted,
                    existingRemarks = if (overlay.encrypted) vaultSuggestedRemarks else normalSuggestedRemarks,
                    onDismiss = {
                        composerDraftViewModel.resetDraft(defaultRetention)
                        viewModel.dismissOverlay()
                    },
                    onSaved = {
                        val encrypted = overlay.encrypted
                        composerDraftViewModel.resetDraft(defaultRetention)
                        viewModel.dismissOverlay()
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            if (encrypted) vaultListState.scrollToItem(0) else activeListState.scrollToItem(0)
                        }
                        viewModel.reportSaved(encrypted)
                    }
                )
            }
        }

        MainOverlay.Settings -> SettingsSheet(
            defaultRetention = defaultRetention,
            archiveRetention = archiveRetention,
            isLockEnabled = lockConfig.isValidConfigured,
            isVaultUnlocked = isVaultUnlocked,
            onRetentionSelect = viewModel::setDefaultRetention,
            onArchiveRetentionSelect = viewModel::setArchiveRetention,
            onSetupLock = { viewModel.showOverlay(MainOverlay.SetupLock) },
            onChangePassword = { viewModel.showOverlay(MainOverlay.ChangePassword) },
            onChangeSecurityQuestions = { viewModel.showOverlay(MainOverlay.ChangeQuestions) },
            onLockNow = {
                onVaultLocked()
                viewModel.dismissOverlay()
                viewModel.reportLocked()
            },
            onDisableLock = { viewModel.showOverlay(MainOverlay.DisableLock) },
            onDismiss = viewModel::dismissOverlay
        )

        MainOverlay.SetupLock -> SetupAppLockSheet(
            appLockStore = appLockStore,
            onDismiss = viewModel::dismissOverlay,
            onCompleted = {
                onVaultUnlocked()
                viewModel.selectTab(MainTab.VAULT)
                viewModel.dismissOverlay()
                viewModel.reportLockEnabled()
            }
        )

        MainOverlay.ChangePassword -> ChangePasswordSheet(
            config = lockConfig,
            appLockStore = appLockStore,
            onDismiss = viewModel::dismissOverlay,
            onCompleted = {
                viewModel.dismissOverlay()
                viewModel.reportPasswordUpdated()
            }
        )

        MainOverlay.ChangeQuestions -> ChangeSecurityQuestionsSheet(
            config = lockConfig,
            appLockStore = appLockStore,
            onDismiss = viewModel::dismissOverlay,
            onCompleted = {
                viewModel.dismissOverlay()
                viewModel.reportQuestionsUpdated()
            }
        )

        MainOverlay.DisableLock -> DisableAppLockDialog(
            config = lockConfig,
            encryptedItemCount = encryptedCount,
            appLockStore = appLockStore,
            onClearEncryptedItems = viewModel::clearEncryptedItems,
            onDismiss = viewModel::dismissOverlay,
            onDisabled = {
                onVaultLocked()
                viewModel.dismissOverlay()
                viewModel.reportLockDisabled()
            }
        )

        MainOverlay.ArchiveRetention -> ArchiveRetentionDialog(
            archiveRetention = archiveRetention,
            onSelect = { policy ->
                viewModel.dismissOverlay()
                viewModel.setArchiveRetention(policy)
            },
            onDismiss = viewModel::dismissOverlay
        )

        is MainOverlay.Detail -> {
            val item = snapshot.items.firstOrNull { it.id == overlay.itemId }
            if (item != null && (!item.isEncrypted || isVaultUnlocked)) {
                ItemDetailSheet(
                    item = item,
                    isWidgetShortcut = snapshot.widgetShortcutItemId == item.id,
                    nowMillis = nowMillis,
                    attachmentFile = repository.attachmentFile(item.imageFileName),
                    onDismiss = viewModel::dismissOverlay,
                    onCopy = { actions.copy(item) },
                    onViewImage = {
                        viewModel.showOverlay(
                            item.imageFileName?.let { MainOverlay.Viewer(it) }
                        )
                    },
                    onEdit = { viewModel.showOverlay(MainOverlay.EditText(item.id)) },
                    onComplete = {
                        viewModel.dismissOverlay()
                        viewModel.complete(item)
                    },
                    onRestore = {
                        viewModel.dismissOverlay()
                        viewModel.restore(item)
                    },
                    onRequestDelete = { viewModel.showOverlay(MainOverlay.ConfirmDelete(item.id)) }
                )
            } else {
                LaunchedEffect(overlay.itemId, isVaultUnlocked) { viewModel.dismissOverlay() }
            }
        }

        is MainOverlay.Viewer -> {
            val belongsToEncrypted = snapshot.items.any {
                it.imageFileName == overlay.imageFileName && it.isEncrypted
            }
            if (!belongsToEncrypted || isVaultUnlocked) {
                ZoomableImageDialog(
                    file = repository.attachmentFile(overlay.imageFileName),
                    onDismiss = viewModel::dismissOverlay
                )
            } else {
                LaunchedEffect(overlay.imageFileName, isVaultUnlocked) { viewModel.dismissOverlay() }
            }
        }

        is MainOverlay.ConfirmDelete -> {
            val item = snapshot.items.firstOrNull { it.id == overlay.itemId }
            if (item != null && (!item.isEncrypted || isVaultUnlocked)) {
                ConfirmDeleteDialog(
                    item = item,
                    onConfirm = {
                        viewModel.dismissOverlay()
                        viewModel.deletePermanently(item)
                    },
                    onDismiss = viewModel::dismissOverlay
                )
            } else {
                LaunchedEffect(overlay.itemId, isVaultUnlocked) { viewModel.dismissOverlay() }
            }
        }

        is MainOverlay.EditRetention -> {
            val item = snapshot.items.firstOrNull { it.id == overlay.itemId }
            if (item != null && (!item.isEncrypted || isVaultUnlocked)) {
                RetentionDialog(
                    item = item,
                    onSelect = { policy ->
                        viewModel.dismissOverlay()
                        viewModel.updateRetention(item, policy)
                    },
                    onDismiss = viewModel::dismissOverlay
                )
            } else {
                LaunchedEffect(overlay.itemId, isVaultUnlocked) { viewModel.dismissOverlay() }
            }
        }

        is MainOverlay.EditText -> {
            val item = snapshot.items.firstOrNull { it.id == overlay.itemId }
            if (item != null && (!item.isEncrypted || isVaultUnlocked)) {
                EditItemSheet(
                    item = item,
                    existingRemarks = if (item.isEncrypted) vaultSuggestedRemarks else normalSuggestedRemarks,
                    onDismiss = viewModel::dismissOverlay,
                    onSave = { text, remark, useRaw ->
                        viewModel.dismissOverlay()
                        viewModel.updateItemText(item.id, text, remark, useRaw)
                    }
                )
            } else {
                LaunchedEffect(overlay.itemId, isVaultUnlocked) { viewModel.dismissOverlay() }
            }
        }
    }
    }
}
