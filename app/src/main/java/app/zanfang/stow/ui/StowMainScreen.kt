package app.zanfang.stow.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.zanfang.stow.BuildConfig
import app.zanfang.stow.data.AppLockConfig
import app.zanfang.stow.data.AppLockStore
import app.zanfang.stow.data.ArchiveRetentionPolicy
import app.zanfang.stow.data.ImageImportPipeline
import app.zanfang.stow.data.ItemKind
import app.zanfang.stow.data.ItemStatus
import app.zanfang.stow.data.MutationResult
import app.zanfang.stow.data.PreferencesStore
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.data.StagedImageResult
import app.zanfang.stow.data.StoreHealth
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.data.StowRepository
import app.zanfang.stow.domain.RemarkFilter
import app.zanfang.stow.domain.RemarkOrganizer
import app.zanfang.stow.domain.normalizeRemark
import app.zanfang.stow.ui.components.LocalImagePreview
import app.zanfang.stow.ui.components.RemarkBadge
import app.zanfang.stow.ui.components.RemarkFilterAndGroupBar
import app.zanfang.stow.ui.components.RemarkGroupHeader
import app.zanfang.stow.ui.components.RemarkInputSection
import app.zanfang.stow.ui.components.StowComposerContent
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.util.ClipboardHelper
import app.zanfang.stow.util.TimeFormatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class MainTab { ACTIVE, ARCHIVE, VAULT }

data class PendingRouteCommand(
    val id: Long = System.nanoTime(),
    val action: String,
    val itemId: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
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
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalStowColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val snapshot by repository.snapshot.collectAsState()
    val defaultRetention by preferencesStore.defaultRetentionFlow
        .collectAsState(initial = RetentionPolicy.HOURS_24)
    val archiveRetentionState by preferencesStore.archiveRetentionFlow
        .collectAsState(initial = null)
    val archiveRetention = archiveRetentionState ?: ArchiveRetentionPolicy.DAYS_7

    var activeTab by rememberSaveable { mutableStateOf(MainTab.ACTIVE) }
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // 备注筛选与分组视图状态（待用区与加密区完全隔离）
    var activeRemarkFilterKey by rememberSaveable { mutableStateOf("") }
    var activeGroupedByRemark by rememberSaveable { mutableStateOf(false) }
    var activeCollapsedGroupKeys by remember { mutableStateOf(emptySet<String>()) }
    var vaultRemarkFilterKey by rememberSaveable { mutableStateOf("") }
    var vaultGroupedByRemark by rememberSaveable { mutableStateOf(false) }
    var vaultCollapsedGroupKeys by remember { mutableStateOf(emptySet<String>()) }
    val activeListState = rememberLazyListState()
    val vaultListState = rememberLazyListState()

    // 浮层与弹窗状态
    var showComposerSheet by rememberSaveable { mutableStateOf(false) }
    var composerForEncrypted by rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showSetupLockSheet by rememberSaveable { mutableStateOf(false) }
    var showChangePasswordSheet by rememberSaveable { mutableStateOf(false) }
    var showChangeQuestionsSheet by rememberSaveable { mutableStateOf(false) }
    var showDisableLockDialog by rememberSaveable { mutableStateOf(false) }
    var detailItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var fullScreenImageFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteConfirmItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var retentionEditItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var textEditItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var showArchiveRetentionDialog by rememberSaveable { mutableStateOf(false) }

    // 当加密区重新上锁时，自动关闭可能打开的加密条目相关弹窗并清空加密区筛选状态
    LaunchedEffect(isVaultUnlocked) {
        if (!isVaultUnlocked) {
            vaultRemarkFilterKey = ""
            vaultGroupedByRemark = false
            vaultCollapsedGroupKeys = emptySet()
            if (composerForEncrypted && showComposerSheet) {
                composerDraftViewModel.resetDraft(defaultRetention)
                showComposerSheet = false
                composerForEncrypted = false
            }
            val currentItems = snapshot.items
            if (detailItemId != null && currentItems.any { it.id == detailItemId && it.isEncrypted }) {
                detailItemId = null
            }
            if (deleteConfirmItemId != null && currentItems.any { it.id == deleteConfirmItemId && it.isEncrypted }) {
                deleteConfirmItemId = null
            }
            if (retentionEditItemId != null && currentItems.any { it.id == retentionEditItemId && it.isEncrypted }) {
                retentionEditItemId = null
            }
            if (textEditItemId != null && currentItems.any { it.id == textEditItemId && it.isEncrypted }) {
                textEditItemId = null
            }
            if (fullScreenImageFileName != null && currentItems.any { it.imageFileName == fullScreenImageFileName && it.isEncrypted }) {
                fullScreenImageFileName = null
            }
        }
    }

    // 启动初始化 & 回收策略变更后校正（等待真实持久化回收策略后再清理已收走，避免误删）
    LaunchedEffect(archiveRetentionState) {
        val loadedPolicy = archiveRetentionState ?: return@LaunchedEffect
        repository.reconcileExpiredItems(archiveRetentionMillis = loadedPolicy.durationMillis)
        nowMillis = System.currentTimeMillis()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    val policy = archiveRetentionState ?: preferencesStore.archiveRetentionFlow.first()
                    repository.reconcileExpiredItems(archiveRetentionMillis = policy.durationMillis)
                    nowMillis = System.currentTimeMillis()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 前台停留跨到期点/回收清理点调度：精准等待最早触发点后立即校正
    LaunchedEffect(snapshot.items, archiveRetentionState) {
        val loadedPolicy = archiveRetentionState ?: return@LaunchedEffect
        val nextExpireAt = snapshot.items
            .asSequence()
            .filter { it.status == ItemStatus.ACTIVE && it.expiresAt != null }
            .mapNotNull { it.expiresAt }
            .minOrNull()
        val nextPurgeAt = snapshot.items
            .asSequence()
            .mapNotNull { it.purgeAtMillis(loadedPolicy.durationMillis) }
            .minOrNull()
        val nextEventAt = listOfNotNull(nextExpireAt, nextPurgeAt).minOrNull()
        if (nextEventAt != null) {
            val wait = (nextEventAt - System.currentTimeMillis()).coerceAtLeast(0L)
            delay(wait + 150L)
            repository.reconcileExpiredItems(archiveRetentionMillis = loadedPolicy.durationMillis)
            nowMillis = System.currentTimeMillis()
        }
    }

    // 每分钟刷新一次剩余时间文案
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    // 消费来自微件或冷/热启动的路由指令（按命令 ID 精准确认，不阻塞等待 Snackbar）
    LaunchedEffect(pendingRoute?.id) {
        val cmd = pendingRoute ?: return@LaunchedEffect
        val now = System.currentTimeMillis()
        val policy = archiveRetentionState ?: preferencesStore.archiveRetentionFlow.first()
        val latest = repository.reconcileExpiredItems(now, policy.durationMillis)
        nowMillis = now
        var invalidShortcutMessage: String? = null
        when (cmd.action) {
            MainRoute.ACTION_OPEN_COMPOSER -> {
                activeTab = MainTab.ACTIVE
                composerForEncrypted = false
                showComposerSheet = true
            }
            MainRoute.ACTION_OPEN_SHORTCUT -> {
                activeTab = MainTab.ACTIVE
                val targetId = cmd.itemId
                val valid = latest.items.firstOrNull {
                    it.id == targetId &&
                        !it.isEncrypted &&
                        latest.widgetShortcutItemId == targetId &&
                        it.status == ItemStatus.ACTIVE &&
                        !it.isExpiredAt(now)
                }
                if (valid != null) {
                    detailItemId = valid.id
                } else {
                    detailItemId = null
                    invalidShortcutMessage = "这条快捷内容已经收走或过期了"
                }
            }
            else -> {
                activeTab = MainTab.ACTIVE
            }
        }
        onRouteConsumed(cmd.id)
        if (invalidShortcutMessage != null) {
            scope.launch {
                snackbarHostState.showSnackbar(invalidShortcutMessage)
            }
        }
    }

    val query = searchQuery.trim().lowercase()
    val activeBaseItems = remember(snapshot.items, nowMillis) {
        snapshot.items
            .filter { !it.isEncrypted && it.status == ItemStatus.ACTIVE && !it.isExpiredAt(nowMillis) }
            .sortedWith(
                compareByDescending<StowItem> { it.isPinned }
                    .thenByDescending { it.createdAt }
            )
    }
    val activeSearchMatched = remember(activeBaseItems, query) {
        activeBaseItems.filter { item -> matchesQuery(item, query) }
    }
    val effectiveActiveRemarkFilter = remember(activeRemarkFilterKey, activeBaseItems) {
        RemarkOrganizer.resolveEffectiveFilter(
            RemarkFilter.fromStateKey(activeRemarkFilterKey),
            activeBaseItems
        )
    }
    LaunchedEffect(effectiveActiveRemarkFilter, activeRemarkFilterKey) {
        val resolvedKey = effectiveActiveRemarkFilter.toStateKey()
        if (resolvedKey != activeRemarkFilterKey) {
            activeRemarkFilterKey = resolvedKey
        }
    }
    val activeCategoryBar = remember(activeSearchMatched, effectiveActiveRemarkFilter) {
        RemarkOrganizer.buildCategoryBar(activeSearchMatched, effectiveActiveRemarkFilter)
    }
    val filteredActive = remember(activeSearchMatched, effectiveActiveRemarkFilter) {
        RemarkOrganizer.filterByRemark(activeSearchMatched, effectiveActiveRemarkFilter)
    }
    val activeGroups = remember(filteredActive) {
        RemarkOrganizer.groupByRemark(filteredActive)
    }
    val showActiveRemarkBar = activeBaseItems.isNotEmpty() &&
        (activeBaseItems.any { normalizeRemark(it.remark) != null } || activeGroupedByRemark)

    LaunchedEffect(effectiveActiveRemarkFilter, activeGroupedByRemark, query) {
        activeListState.scrollToItem(0)
    }

    val filteredArchive = remember(snapshot.items, query, nowMillis, archiveRetentionState) {
        val purgeMillis = archiveRetentionState?.durationMillis
        snapshot.items
            .filter {
                !it.isEncrypted &&
                    (it.status != ItemStatus.ACTIVE || it.isExpiredAt(nowMillis)) &&
                    !it.shouldPurgeArchivedAt(nowMillis, purgeMillis)
            }
            .filter { item -> matchesQuery(item, query) }
            .sortedByDescending { it.completedAt ?: it.archivedAt ?: it.updatedAt }
    }
    val encryptedItemCount = remember(snapshot.items) {
        snapshot.items.count { it.isEncrypted }
    }
    val vaultBaseItems = remember(snapshot.items, isVaultUnlocked) {
        if (!isVaultUnlocked) {
            emptyList()
        } else {
            snapshot.items
                .filter { it.isEncrypted }
                .sortedWith(
                    compareByDescending<StowItem> { it.isPinned }
                        .thenByDescending { it.createdAt }
                )
        }
    }
    val vaultSearchMatched = remember(vaultBaseItems, query) {
        vaultBaseItems.filter { item -> matchesQuery(item, query) }
    }
    val effectiveVaultRemarkFilter = remember(vaultRemarkFilterKey, vaultBaseItems) {
        RemarkOrganizer.resolveEffectiveFilter(
            RemarkFilter.fromStateKey(vaultRemarkFilterKey),
            vaultBaseItems
        )
    }
    LaunchedEffect(effectiveVaultRemarkFilter, vaultRemarkFilterKey) {
        val resolvedKey = effectiveVaultRemarkFilter.toStateKey()
        if (resolvedKey != vaultRemarkFilterKey) {
            vaultRemarkFilterKey = resolvedKey
        }
    }
    val vaultCategoryBar = remember(vaultSearchMatched, effectiveVaultRemarkFilter) {
        RemarkOrganizer.buildCategoryBar(vaultSearchMatched, effectiveVaultRemarkFilter)
    }
    val filteredVault = remember(vaultSearchMatched, effectiveVaultRemarkFilter) {
        RemarkOrganizer.filterByRemark(vaultSearchMatched, effectiveVaultRemarkFilter)
    }
    val vaultGroups = remember(filteredVault) {
        RemarkOrganizer.groupByRemark(filteredVault)
    }
    val showVaultRemarkBar = vaultBaseItems.isNotEmpty() &&
        (vaultBaseItems.any { normalizeRemark(it.remark) != null } || vaultGroupedByRemark)

    LaunchedEffect(effectiveVaultRemarkFilter, vaultGroupedByRemark, query, isVaultUnlocked) {
        if (isVaultUnlocked) {
            vaultListState.scrollToItem(0)
        }
    }

    val normalSuggestedRemarks = remember(snapshot.items) {
        RemarkOrganizer.suggestRemarks(snapshot.items.filter { !it.isEncrypted })
    }
    val vaultSuggestedRemarks = remember(vaultBaseItems, isVaultUnlocked) {
        if (!isVaultUnlocked) emptyList() else RemarkOrganizer.suggestRemarks(vaultBaseItems)
    }

    fun copyItem(item: StowItem) {
        val toCopy = item.copyableText() ?: return
        val shouldShowFallbackMessage = ClipboardHelper.copyText(
            context = context,
            label = item.kind.label,
            text = toCopy,
            isSensitive = item.kind == ItemKind.PICKUP_CODE
        )
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (shouldShowFallbackMessage) {
            scope.launch {
                snackbarHostState.showSnackbar("已复制")
            }
        }
    }

    fun completeItem(item: StowItem) {
        scope.launch {
            val res = repository.markCompleted(item.id)
            when (res) {
                is MutationResult.Success -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val snack = snackbarHostState.showSnackbar(
                        message = "已收走",
                        actionLabel = "撤销",
                        duration = SnackbarDuration.Short
                    )
                    if (snack == SnackbarResult.ActionPerformed) {
                        val undoRes = repository.undoComplete(item.id)
                        if (undoRes is MutationResult.Success && undoRes.item?.status == ItemStatus.ARCHIVED) {
                            snackbarHostState.showSnackbar("这条已经过期了，继续留在「已收走」")
                        }
                    }
                }
                is MutationResult.Failure -> {
                    snackbarHostState.showSnackbar(res.message)
                }
            }
        }
    }

    Scaffold(
        containerColor = colors.canvasBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            if (!snapshot.isReadOnly) {
                when {
                    activeTab == MainTab.ACTIVE -> {
                        ExtendedFloatingActionButton(
                            onClick = {
                                composerForEncrypted = false
                                showComposerSheet = true
                            },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                            text = { Text("暂放", style = MaterialTheme.typography.titleMedium) }
                        )
                    }
                    activeTab == MainTab.VAULT && lockConfig.isValidConfigured && isVaultUnlocked -> {
                        ExtendedFloatingActionButton(
                            onClick = {
                                composerForEncrypted = true
                                composerDraftViewModel.resetDraft(RetentionPolicy.KEEP)
                                showComposerSheet = true
                            },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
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
            Spacer(modifier = Modifier.height(6.dp))

            // 顶部栏
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "暂放",
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp),
                    color = colors.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = {
                            searchExpanded = !searchExpanded
                            if (!searchExpanded) searchQuery = ""
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (searchExpanded) Icons.Outlined.Close else Icons.Outlined.Search,
                            contentDescription = if (searchExpanded) "关闭搜索" else "搜索",
                            tint = colors.textPrimary
                        )
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "设置",
                            tint = colors.textPrimary
                        )
                    }
                }
            }

            // 只读损坏保护提示条
            val health = snapshot.health
            if (health is StoreHealth.CorruptedReadOnly) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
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

            // 搜索栏
            if (searchExpanded) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("搜取件码、车位、链接或备注…", color = colors.textSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "清空搜索")
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = colors.cardBorder,
                        focusedContainerColor = colors.cardSurface,
                        unfocusedContainerColor = colors.cardSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 三页切换 Pill（待用 / 已收走 / 加密区）
            SegmentedTabBar(
                activeTab = activeTab,
                activeCount = activeSearchMatched.size,
                archiveCount = filteredArchive.size,
                vaultCount = if (isVaultUnlocked) vaultSearchMatched.size else null,
                isVaultUnlocked = isVaultUnlocked,
                onSelect = { activeTab = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 主列表 / 加密暂放区
            if (activeTab == MainTab.VAULT) {
                when {
                    !lockConfig.isValidConfigured -> {
                        VaultNotConfiguredView(
                            onSetupClick = { showSetupLockSheet = true }
                        )
                    }
                    !isVaultUnlocked -> {
                        VaultUnlockCard(
                            config = lockConfig,
                            appLockStore = appLockStore,
                            onUnlocked = onVaultUnlocked,
                            onPasswordResetAndUnlocked = {
                                onVaultUnlocked()
                                scope.launch { snackbarHostState.showSnackbar("密码已重置") }
                            }
                        )
                    }
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.subtleSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LockOpen,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "加密区已解锁 · 切出自动上锁",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                }
                                TextButton(
                                    onClick = onVaultLocked,
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Text("立即上锁")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (showVaultRemarkBar) {
                            RemarkFilterAndGroupBar(
                                model = vaultCategoryBar,
                                selectedFilter = effectiveVaultRemarkFilter,
                                isGrouped = vaultGroupedByRemark,
                                onSelectFilter = { filter -> vaultRemarkFilterKey = filter.toStateKey() },
                                onToggleGrouped = { vaultGroupedByRemark = !vaultGroupedByRemark }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        if (filteredVault.isEmpty()) {
                            EmptyStateView(
                                tab = MainTab.VAULT,
                                hasSearchQuery = query.isNotEmpty(),
                                hasRemarkFilter = effectiveVaultRemarkFilter != RemarkFilter.All,
                                onClearRemarkFilter = { vaultRemarkFilterKey = "" },
                                onCreateClick = {
                                    composerForEncrypted = true
                                    composerDraftViewModel.resetDraft(RetentionPolicy.KEEP)
                                    showComposerSheet = true
                                }
                            )
                        } else {
                            LazyColumn(
                                state = vaultListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (vaultGroupedByRemark) {
                                    vaultGroups.forEach { group ->
                                        val collapsed = group.key in vaultCollapsedGroupKeys
                                        item(key = "vault_header_${group.key}") {
                                            RemarkGroupHeader(
                                                group = group,
                                                collapsed = collapsed,
                                                onToggleCollapse = {
                                                    vaultCollapsedGroupKeys = if (collapsed) {
                                                        vaultCollapsedGroupKeys - group.key
                                                    } else {
                                                        vaultCollapsedGroupKeys + group.key
                                                    }
                                                }
                                            )
                                        }
                                        if (!collapsed) {
                                            items(group.items, key = { it.id }) { item ->
                                                ActiveStowCard(
                                                    item = item,
                                                    isWidgetShortcut = false,
                                                    isEncryptedCard = true,
                                                    nowMillis = nowMillis,
                                                    attachmentFile = repository.attachmentFile(item.imageFileName),
                                                    onOpenDetail = { detailItemId = item.id },
                                                    onCopy = { copyItem(item) },
                                                    onViewImage = { fullScreenImageFileName = item.imageFileName },
                                                    onComplete = { deleteConfirmItemId = item.id },
                                                    onTogglePin = {
                                                        scope.launch {
                                                            val res = repository.togglePin(item.id)
                                                            if (res is MutationResult.Failure) {
                                                                snackbarHostState.showSnackbar(res.message)
                                                            }
                                                        }
                                                    },
                                                    onToggleWidgetShortcut = {},
                                                    onChangeRetention = { retentionEditItemId = item.id },
                                                    onEditText = { textEditItemId = item.id },
                                                    onRequestDelete = { deleteConfirmItemId = item.id }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    items(filteredVault, key = { it.id }) { item ->
                                        ActiveStowCard(
                                            item = item,
                                            isWidgetShortcut = false,
                                            isEncryptedCard = true,
                                            nowMillis = nowMillis,
                                            attachmentFile = repository.attachmentFile(item.imageFileName),
                                            onOpenDetail = { detailItemId = item.id },
                                            onCopy = { copyItem(item) },
                                            onViewImage = { fullScreenImageFileName = item.imageFileName },
                                            onComplete = { deleteConfirmItemId = item.id },
                                            onTogglePin = {
                                                scope.launch {
                                                    val res = repository.togglePin(item.id)
                                                    if (res is MutationResult.Failure) {
                                                        snackbarHostState.showSnackbar(res.message)
                                                    }
                                                }
                                            },
                                            onToggleWidgetShortcut = {},
                                            onChangeRetention = { retentionEditItemId = item.id },
                                            onEditText = { textEditItemId = item.id },
                                            onRequestDelete = { deleteConfirmItemId = item.id }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (activeTab == MainTab.ACTIVE) {
                if (showActiveRemarkBar) {
                    RemarkFilterAndGroupBar(
                        model = activeCategoryBar,
                        selectedFilter = effectiveActiveRemarkFilter,
                        isGrouped = activeGroupedByRemark,
                        onSelectFilter = { filter -> activeRemarkFilterKey = filter.toStateKey() },
                        onToggleGrouped = { activeGroupedByRemark = !activeGroupedByRemark }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (filteredActive.isEmpty()) {
                    EmptyStateView(
                        tab = MainTab.ACTIVE,
                        hasSearchQuery = query.isNotEmpty(),
                        hasRemarkFilter = effectiveActiveRemarkFilter != RemarkFilter.All,
                        onClearRemarkFilter = { activeRemarkFilterKey = "" },
                        onCreateClick = {
                            composerForEncrypted = false
                            showComposerSheet = true
                        }
                    )
                } else {
                    LazyColumn(
                        state = activeListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (activeGroupedByRemark) {
                            activeGroups.forEach { group ->
                                val collapsed = group.key in activeCollapsedGroupKeys
                                item(key = "active_header_${group.key}") {
                                    RemarkGroupHeader(
                                        group = group,
                                        collapsed = collapsed,
                                        onToggleCollapse = {
                                            activeCollapsedGroupKeys = if (collapsed) {
                                                activeCollapsedGroupKeys - group.key
                                            } else {
                                                activeCollapsedGroupKeys + group.key
                                            }
                                        }
                                    )
                                }
                                if (!collapsed) {
                                    items(group.items, key = { it.id }) { item ->
                                        ActiveStowCard(
                                            item = item,
                                            isWidgetShortcut = snapshot.widgetShortcutItemId == item.id,
                                            isEncryptedCard = false,
                                            nowMillis = nowMillis,
                                            attachmentFile = repository.attachmentFile(item.imageFileName),
                                            onOpenDetail = { detailItemId = item.id },
                                            onCopy = { copyItem(item) },
                                            onViewImage = { fullScreenImageFileName = item.imageFileName },
                                            onComplete = { completeItem(item) },
                                            onTogglePin = {
                                                scope.launch {
                                                    val res = repository.togglePin(item.id)
                                                    if (res is MutationResult.Failure) {
                                                        snackbarHostState.showSnackbar(res.message)
                                                    }
                                                }
                                            },
                                            onToggleWidgetShortcut = {
                                                scope.launch {
                                                    val nextId = if (snapshot.widgetShortcutItemId == item.id) null else item.id
                                                    val res = repository.setWidgetShortcut(nextId)
                                                    when (res) {
                                                        is MutationResult.Success -> snackbarHostState.showSnackbar(
                                                            if (nextId != null) "已放到桌面卡片" else "已从桌面卡片移除"
                                                        )
                                                        is MutationResult.Failure -> snackbarHostState.showSnackbar(res.message)
                                                    }
                                                }
                                            },
                                            onChangeRetention = { retentionEditItemId = item.id },
                                            onEditText = { textEditItemId = item.id },
                                            onRequestDelete = { deleteConfirmItemId = item.id }
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filteredActive, key = { it.id }) { item ->
                                ActiveStowCard(
                                    item = item,
                                    isWidgetShortcut = snapshot.widgetShortcutItemId == item.id,
                                    isEncryptedCard = false,
                                    nowMillis = nowMillis,
                                    attachmentFile = repository.attachmentFile(item.imageFileName),
                                    onOpenDetail = { detailItemId = item.id },
                                    onCopy = { copyItem(item) },
                                    onViewImage = { fullScreenImageFileName = item.imageFileName },
                                    onComplete = { completeItem(item) },
                                    onTogglePin = {
                                        scope.launch {
                                            val res = repository.togglePin(item.id)
                                            if (res is MutationResult.Failure) {
                                                snackbarHostState.showSnackbar(res.message)
                                            }
                                        }
                                    },
                                    onToggleWidgetShortcut = {
                                        scope.launch {
                                            val nextId = if (snapshot.widgetShortcutItemId == item.id) null else item.id
                                            val res = repository.setWidgetShortcut(nextId)
                                            when (res) {
                                                is MutationResult.Success -> snackbarHostState.showSnackbar(
                                                    if (nextId != null) "已放到桌面卡片" else "已从桌面卡片移除"
                                                )
                                                is MutationResult.Failure -> snackbarHostState.showSnackbar(res.message)
                                            }
                                        }
                                    },
                                    onChangeRetention = { retentionEditItemId = item.id },
                                    onEditText = { textEditItemId = item.id },
                                    onRequestDelete = { deleteConfirmItemId = item.id }
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.subtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (archiveRetention == ArchiveRetentionPolicy.NEVER) {
                                    "已收走的内容不会自动删除"
                                } else {
                                    "已收走满 ${archiveRetention.label}后自动彻底删除"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { showArchiveRetentionDialog = true },
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text("调整")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (filteredArchive.isEmpty()) {
                    EmptyStateView(
                        tab = MainTab.ARCHIVE,
                        hasSearchQuery = query.isNotEmpty(),
                        archiveRetention = archiveRetention,
                        onCreateClick = {
                            composerForEncrypted = false
                            showComposerSheet = true
                        }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredArchive, key = { it.id }) { item ->
                            ArchiveStowCard(
                                item = item,
                                archiveRetention = archiveRetention,
                                nowMillis = nowMillis,
                                attachmentFile = repository.attachmentFile(item.imageFileName),
                                onOpenDetail = { detailItemId = item.id },
                                onViewImage = { fullScreenImageFileName = item.imageFileName },
                                onRestore = {
                                    scope.launch {
                                        val res = repository.restoreToActive(item.id)
                                        when (res) {
                                            is MutationResult.Success -> snackbarHostState.showSnackbar("已放回待用，重新开始计时")
                                            is MutationResult.Failure -> snackbarHostState.showSnackbar(res.message)
                                        }
                                    }
                                },
                                onRequestDelete = { deleteConfirmItemId = item.id }
                            )
                        }
                    }
                }
            }
        }
    }

    // 新建暂放 BottomSheet（ViewModel 托管草稿，旋转不丢暂存图）
    if (showComposerSheet) {
        val effectiveRetention = if (composerForEncrypted) RetentionPolicy.KEEP else defaultRetention
        ComposerModalSheet(
            draftViewModel = composerDraftViewModel,
            defaultRetention = effectiveRetention,
            isEncrypted = composerForEncrypted,
            existingRemarks = if (composerForEncrypted) vaultSuggestedRemarks else normalSuggestedRemarks,
            onDismiss = {
                composerDraftViewModel.resetDraft(defaultRetention)
                showComposerSheet = false
                composerForEncrypted = false
            },
            onSaved = {
                val savedEncrypted = composerForEncrypted
                composerDraftViewModel.resetDraft(defaultRetention)
                showComposerSheet = false
                composerForEncrypted = false
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    if (savedEncrypted) {
                        vaultListState.scrollToItem(0)
                    } else {
                        activeListState.scrollToItem(0)
                    }
                    snackbarHostState.showSnackbar(if (savedEncrypted) "已放入加密暂放区" else "已放入待用")
                }
            }
        )
    }

    // 详情弹窗
    val detailItem = detailItemId?.let { id -> snapshot.items.firstOrNull { it.id == id } }
    if (detailItem != null && (!detailItem.isEncrypted || isVaultUnlocked)) {
        ItemDetailSheet(
            item = detailItem,
            isWidgetShortcut = snapshot.widgetShortcutItemId == detailItem.id,
            nowMillis = nowMillis,
            attachmentFile = repository.attachmentFile(detailItem.imageFileName),
            onDismiss = { detailItemId = null },
            onCopy = { copyItem(detailItem) },
            onViewImage = {
                detailItemId = null
                fullScreenImageFileName = detailItem.imageFileName
            },
            onEdit = {
                val id = detailItem.id
                detailItemId = null
                textEditItemId = id
            },
            onComplete = {
                detailItemId = null
                completeItem(detailItem)
            },
            onRestore = {
                detailItemId = null
                scope.launch {
                    val res = repository.restoreToActive(detailItem.id)
                    if (res is MutationResult.Success) {
                        snackbarHostState.showSnackbar("已放回待用，重新开始计时")
                    }
                }
            },
            onRequestDelete = {
                detailItemId = null
                deleteConfirmItemId = detailItem.id
            }
        )
    }

    // 全屏查看大图 Dialog
    val imageFile = fullScreenImageFileName?.let { repository.attachmentFile(it) }
    if (fullScreenImageFileName != null) {
        FullScreenImageDialog(
            file = imageFile,
            onDismiss = { fullScreenImageFileName = null }
        )
    }

    // 修改期限弹窗
    val retentionTarget = retentionEditItemId?.let { id -> snapshot.items.firstOrNull { it.id == id } }
    if (retentionTarget != null) {
        AlertDialog(
            onDismissRequest = { retentionEditItemId = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("保留时间") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RetentionPolicy.entries.forEach { policy ->
                        val selected = retentionTarget.retention == policy
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else colors.subtleSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    val id = retentionTarget.id
                                    retentionEditItemId = null
                                    scope.launch {
                                        val res = repository.updateRetention(id, policy)
                                        if (res is MutationResult.Success) {
                                            snackbarHostState.showSnackbar(
                                                if (policy == RetentionPolicy.KEEP) "已改为一直保留" else "已改为保留 ${policy.label}"
                                            )
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(policy.label, color = colors.textPrimary)
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "当前选中",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { retentionEditItemId = null }) { Text("关闭") }
            }
        )
    }

    // 编辑文本与备注弹窗
    val editTarget = textEditItemId?.let { id -> snapshot.items.firstOrNull { it.id == id } }
    if (editTarget != null) {
        EditItemTextDialog(
            item = editTarget,
            existingRemarks = if (editTarget.isEncrypted) vaultSuggestedRemarks else normalSuggestedRemarks,
            onDismiss = { textEditItemId = null },
            onSave = { newText, newRemark, useRaw ->
                val id = editTarget.id
                textEditItemId = null
                scope.launch {
                    val res = repository.updateItemText(
                        itemId = id,
                        newRawText = newText,
                        useRawTextAsCopyTarget = useRaw,
                        remark = newRemark,
                        updateRemark = true
                    )
                    if (res is MutationResult.Failure) {
                        snackbarHostState.showSnackbar(res.message)
                    }
                }
            }
        )
    }

    // 永久删除二次确认
    val deleteTarget = deleteConfirmItemId?.let { id -> snapshot.items.firstOrNull { it.id == id } }
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmItemId = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("彻底删除这条记录？") },
            text = {
                Text(
                    text = if (deleteTarget.imageFileName != null) {
                        "删掉就找不回来了，里面的图片也会一起清掉。"
                    } else {
                        "删掉就找不回来了。"
                    },
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = deleteTarget.id
                        deleteConfirmItemId = null
                        if (detailItemId == id) detailItemId = null
                        scope.launch {
                            val res = repository.deletePermanently(id)
                            when (res) {
                                is MutationResult.Success -> snackbarHostState.showSnackbar("已删除")
                                is MutationResult.Failure -> snackbarHostState.showSnackbar(res.message)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.dangerTint,
                        contentColor = Color.White
                    )
                ) {
                    Text("删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmItemId = null }) { Text("取消") }
            }
        )
    }

    // 调整已收走回收时间弹窗
    if (showArchiveRetentionDialog) {
        AlertDialog(
            onDismissRequest = { showArchiveRetentionDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("已收走回收时间") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "到期或手动收走的条目超过该时间后，会自动彻底删除（包含附带图片）。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    ArchiveRetentionPolicy.entries.forEach { policy ->
                        val selected = archiveRetention == policy
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else colors.subtleSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    showArchiveRetentionDialog = false
                                    scope.launch {
                                        preferencesStore.setArchiveRetention(policy)
                                        repository.reconcileExpiredItems(archiveRetentionMillis = policy.durationMillis)
                                        nowMillis = System.currentTimeMillis()
                                        snackbarHostState.showSnackbar(
                                            if (policy == ArchiveRetentionPolicy.NEVER) {
                                                "已改为不自动删除"
                                            } else {
                                                "已收走满 ${policy.label}后将自动彻底删除"
                                            }
                                        )
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(policy.label, color = colors.textPrimary)
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = "当前选中",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showArchiveRetentionDialog = false }) { Text("关闭") }
            }
        )
    }

    // 设置与说明 Sheet
    if (showSettingsSheet) {
        SettingsBottomSheet(
            defaultRetention = defaultRetention,
            archiveRetention = archiveRetention,
            isLockEnabled = lockConfig.isValidConfigured,
            isVaultUnlocked = isVaultUnlocked,
            onRetentionSelect = { policy ->
                scope.launch { preferencesStore.setDefaultRetention(policy) }
            },
            onArchiveRetentionSelect = { policy ->
                scope.launch {
                    preferencesStore.setArchiveRetention(policy)
                    repository.reconcileExpiredItems(archiveRetentionMillis = policy.durationMillis)
                    nowMillis = System.currentTimeMillis()
                    snackbarHostState.showSnackbar(
                        if (policy == ArchiveRetentionPolicy.NEVER) {
                            "已改为不自动删除"
                        } else {
                            "已收走满 ${policy.label}后将自动彻底删除"
                        }
                    )
                }
            },
            onSetupLock = {
                showSettingsSheet = false
                showSetupLockSheet = true
            },
            onChangePassword = {
                showSettingsSheet = false
                showChangePasswordSheet = true
            },
            onChangeSecurityQuestions = {
                showSettingsSheet = false
                showChangeQuestionsSheet = true
            },
            onLockNow = {
                showSettingsSheet = false
                onVaultLocked()
                scope.launch { snackbarHostState.showSnackbar("加密暂放区已上锁") }
            },
            onDisableLock = {
                showSettingsSheet = false
                showDisableLockDialog = true
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showSetupLockSheet) {
        SetupAppLockSheet(
            appLockStore = appLockStore,
            onDismiss = { showSetupLockSheet = false },
            onCompleted = {
                onVaultUnlocked()
                activeTab = MainTab.VAULT
                showSetupLockSheet = false
                scope.launch { snackbarHostState.showSnackbar("加密暂放区已开启") }
            }
        )
    }

    if (showChangePasswordSheet && lockConfig.isValidConfigured) {
        ChangePasswordSheet(
            config = lockConfig,
            appLockStore = appLockStore,
            onDismiss = { showChangePasswordSheet = false },
            onCompleted = {
                showChangePasswordSheet = false
                scope.launch { snackbarHostState.showSnackbar("密码已更新") }
            }
        )
    }

    if (showChangeQuestionsSheet && lockConfig.isValidConfigured) {
        ChangeSecurityQuestionsSheet(
            config = lockConfig,
            appLockStore = appLockStore,
            onDismiss = { showChangeQuestionsSheet = false },
            onCompleted = {
                showChangeQuestionsSheet = false
                scope.launch { snackbarHostState.showSnackbar("密保问题已更新") }
            }
        )
    }

    if (showDisableLockDialog && lockConfig.isValidConfigured) {
        DisableAppLockDialog(
            config = lockConfig,
            encryptedItemCount = encryptedItemCount,
            appLockStore = appLockStore,
            onClearEncryptedItems = {
                repository.deleteAllEncryptedItems() is MutationResult.Success
            },
            onDismiss = { showDisableLockDialog = false },
            onDisabled = {
                onVaultLocked()
                showDisableLockDialog = false
                scope.launch { snackbarHostState.showSnackbar("加密暂放区已关闭") }
            }
        )
    }
}

@Composable
private fun SegmentedTabBar(
    activeTab: MainTab,
    activeCount: Int,
    archiveCount: Int,
    vaultCount: Int?,
    isVaultUnlocked: Boolean,
    onSelect: (MainTab) -> Unit
) {
    val colors = LocalStowColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.subtleSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val vaultLabel = if (vaultCount != null) "加密区 ($vaultCount)" else "加密区"
            listOf(
                MainTab.ACTIVE to "待用 ($activeCount)",
                MainTab.ARCHIVE to "已收走 ($archiveCount)",
                MainTab.VAULT to vaultLabel
            ).forEach { (tab, label) ->
                val selected = activeTab == tab
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) colors.cardSurface else Color.Transparent,
                    shadowElevation = if (selected) 1.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable { onSelect(tab) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        if (tab == MainTab.VAULT) {
                            Icon(
                                imageVector = if (isVaultUnlocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = if (selected) colors.textPrimary else colors.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) colors.textPrimary else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultNotConfiguredView(
    onSetupClick: () -> Unit
) {
    val colors = LocalStowColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 60.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Text(
                    text = "加密暂放区未开启",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "设置密码和 3 个密保问题后，可以把敏感信息单独放进这里。访问、添加和删除都需要输入密码，进入软件本身不用输密码。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onSetupClick,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text("开启加密暂放区", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun ActiveStowCard(
    item: StowItem,
    isWidgetShortcut: Boolean,
    isEncryptedCard: Boolean = false,
    nowMillis: Long,
    attachmentFile: File?,
    onOpenDetail: () -> Unit,
    onCopy: () -> Unit,
    onViewImage: () -> Unit,
    onComplete: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleWidgetShortcut: () -> Unit,
    onChangeRetention: () -> Unit,
    onEditText: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val colors = LocalStowColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 顶行：类型胶囊 + 剩余时间 + 标记 + 更多菜单
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KindPill(kind = item.kind)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = TimeFormatters.formatRemaining(item.expiresAt, nowMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (item.isPinned) {
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = "已置顶",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(16.dp)
                    )
                }
                if (isWidgetShortcut) {
                    Icon(
                        imageVector = Icons.Outlined.Widgets,
                        contentDescription = "桌面快捷入口",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .size(16.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "更多操作",
                            tint = colors.textSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (item.isPinned) "取消置顶" else "置顶") },
                            onClick = {
                                menuExpanded = false
                                onTogglePin()
                            }
                        )
                        if (!isEncryptedCard) {
                            DropdownMenuItem(
                                text = { Text(if (isWidgetShortcut) "移出桌面卡片" else "放到桌面卡片") },
                                onClick = {
                                    menuExpanded = false
                                    onToggleWidgetShortcut()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("改保留时间") },
                            onClick = {
                                menuExpanded = false
                                onChangeRetention()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("编辑内容与备注") },
                            onClick = {
                                menuExpanded = false
                                onEditText()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("彻底删除", color = colors.dangerTint) },
                            onClick = {
                                menuExpanded = false
                                onRequestDelete()
                            }
                        )
                    }
                }
            }

            // 内容主体：有图片时采用「左图右文」布局，无图片时常规展示
            val normalizedRemark = normalizeRemark(item.remark)
            val hasTextContent = item.rawText.isNotBlank() ||
                (!item.useRawTextAsCopyTarget && !item.primaryValue.isNullOrBlank())

            if (item.imageFileName != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.subtleSurface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .size(92.dp)
                            .clickable(onClick = onViewImage)
                    ) {
                        LocalImagePreview(
                            file = attachmentFile,
                            contentDescription = "暂放图片缩略图",
                            maxEdgePx = 420,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (hasTextContent) {
                            StowCardTextContent(item = item, compactForThumbnail = true)
                            if (normalizedRemark != null) {
                                RemarkBadge(remark = normalizedRemark)
                            }
                        } else {
                            if (normalizedRemark != null) {
                                RemarkBadge(remark = normalizedRemark)
                            } else {
                                Text(
                                    text = "图片暂放",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "点左侧缩略图查看大图",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                StowCardTextContent(item = item, compactForThumbnail = false)
                if (normalizedRemark != null) {
                    RemarkBadge(remark = normalizedRemark)
                }
            }

            // 底部主操作区（>= 48dp）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasCopyable = item.copyableText() != null
                if (hasCopyable) {
                    Button(
                        onClick = onCopy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("复制", maxLines = 1)
                    }
                } else if (item.imageFileName != null) {
                    Button(
                        onClick = onViewImage,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("查看大图", maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = onComplete,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isEncryptedCard) colors.dangerTint.copy(alpha = 0.45f) else colors.cardBorder
                    ),
                    colors = if (isEncryptedCard) {
                        ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerTint)
                    } else {
                        ButtonDefaults.outlinedButtonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = if (isEncryptedCard) Icons.Outlined.DeleteOutline else Icons.Outlined.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isEncryptedCard) "删除" else "收走", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StowCardTextContent(
    item: StowItem,
    compactForThumbnail: Boolean
) {
    val colors = LocalStowColors.current
    val showPrimary = !item.useRawTextAsCopyTarget && !item.primaryValue.isNullOrBlank()
    when {
        showPrimary && (item.kind == ItemKind.PICKUP_CODE || item.kind == ItemKind.PARKING) -> {
            Text(
                text = item.primaryValue!!,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = if (compactForThumbnail) 22.sp else 26.sp,
                    lineHeight = if (compactForThumbnail) 28.sp else 34.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.textPrimary
            )
            if (!item.secondaryHint.isNullOrBlank()) {
                Text(
                    text = item.secondaryHint,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
            }
            if (item.rawText.isNotBlank() && item.rawText != item.primaryValue) {
                Text(
                    text = item.rawText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        showPrimary && item.kind == ItemKind.LINK -> {
            Text(
                text = item.secondaryHint ?: "网页链接",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.primaryValue!!,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.linkTint,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        else -> {
            if (item.rawText.isNotBlank()) {
                Text(
                    text = item.rawText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    maxLines = if (compactForThumbnail) 3 else 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArchiveStowCard(
    item: StowItem,
    archiveRetention: ArchiveRetentionPolicy,
    nowMillis: Long,
    attachmentFile: File?,
    onOpenDetail: () -> Unit,
    onViewImage: () -> Unit,
    onRestore: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val colors = LocalStowColors.current
    val statusLabel = if (item.status == ItemStatus.COMPLETED) "手动收走" else "到期收走"
    val timeStamp = item.archivedSinceMillis()
    val purgeCountdown = TimeFormatters.formatArchivePurgeRemaining(
        purgeAt = item.purgeAtMillis(archiveRetention.durationMillis),
        nowMillis = nowMillis
    )
    val metaLine = if (purgeCountdown.isNotEmpty()) "$statusLabel · $purgeCountdown" else statusLabel

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    KindPill(kind = item.kind)
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = TimeFormatters.formatShortDateTime(timeStamp),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
            }

            val copyableSummary = item.copyableText()
            val normalizedRemark = normalizeRemark(item.remark)
            if (item.imageFileName != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.subtleSurface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .size(76.dp)
                            .clickable(onClick = onViewImage)
                    ) {
                        LocalImagePreview(
                            file = attachmentFile,
                            contentDescription = "已归档图片缩略图",
                            maxEdgePx = 360,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 76.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!copyableSummary.isNullOrBlank()) {
                            Text(
                                text = copyableSummary,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (normalizedRemark != null) {
                                RemarkBadge(remark = normalizedRemark)
                            }
                        } else {
                            if (normalizedRemark != null) {
                                RemarkBadge(remark = normalizedRemark)
                            } else {
                                Text(
                                    text = "图片附件",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "点左侧缩略图查看大图",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = copyableSummary ?: "图片附件",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (normalizedRemark != null) {
                    RemarkBadge(remark = normalizedRemark)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRestore,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("恢复待用")
                }

                OutlinedButton(
                    onClick = onRequestDelete,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.dangerTint.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerTint),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("彻底删除")
                }
            }
        }
    }
}

@Composable
private fun KindPill(kind: ItemKind) {
    val colors = LocalStowColors.current
    val (bg, fg) = when (kind) {
        ItemKind.PICKUP_CODE -> colors.pickupContainer to colors.pickupTint
        ItemKind.PARKING -> colors.parkingContainer to colors.parkingTint
        ItemKind.LINK -> colors.linkContainer to colors.linkTint
        ItemKind.IMAGE -> colors.imageContainer to colors.imageTint
        ItemKind.NOTE -> colors.subtleSurface to colors.textSecondary
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg
    ) {
        Text(
            text = kind.label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun EmptyStateView(
    tab: MainTab,
    hasSearchQuery: Boolean,
    hasRemarkFilter: Boolean = false,
    archiveRetention: ArchiveRetentionPolicy = ArchiveRetentionPolicy.DAYS_7,
    onClearRemarkFilter: (() -> Unit)? = null,
    onCreateClick: () -> Unit
) {
    val colors = LocalStowColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 80.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            Text(
                text = when {
                    hasRemarkFilter && hasSearchQuery -> "这个备注下没找到匹配内容"
                    hasRemarkFilter -> "这个备注下暂时没有条目"
                    hasSearchQuery -> "没找到相关内容"
                    tab == MainTab.ACTIVE -> "还没有待用内容"
                    tab == MainTab.VAULT -> "加密暂放区还是空的"
                    else -> "还没有收走的内容"
                },
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = when {
                    hasRemarkFilter -> "可以切回「全部」查看所有条目。"
                    hasSearchQuery -> "换个词搜搜看"
                    tab == MainTab.ACTIVE -> "取件码、车位号、临时链接或截图，用完就丢的东西可以先放这。其他应用里也能点「分享」直接存进来。"
                    tab == MainTab.VAULT -> "敏感的备忘、链接或图片都可以放这，只有输入密码后才能查看、添加或删除。"
                    archiveRetention == ArchiveRetentionPolicy.NEVER -> "手动收走或到期的记录会留在这，目前不会自动删除。"
                    else -> "手动收走或到期的记录会先留在这，满 ${archiveRetention.label}后自动彻底删除。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            if (hasRemarkFilter && onClearRemarkFilter != null) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onClearRemarkFilter,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("查看全部")
                }
            } else if (!hasSearchQuery && (tab == MainTab.ACTIVE || tab == MainTab.VAULT)) {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onCreateClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (tab == MainTab.VAULT) "新建加密条目" else "新建一条")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposerModalSheet(
    draftViewModel: ComposerDraftViewModel,
    defaultRetention: RetentionPolicy,
    isEncrypted: Boolean = false,
    existingRemarks: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalStowColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val draft by draftViewModel.state.collectAsState()

    LaunchedEffect(defaultRetention) {
        draftViewModel.applyDefaultRetentionIfUnset(defaultRetention)
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) draftViewModel.importImageUri(uri)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) draftViewModel.importImageUri(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.cardSurface,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            StowComposerContent(
                title = if (isEncrypted) "新建加密暂放" else "新建暂放",
                text = draft.text,
                onTextChange = draftViewModel::updateText,
                retention = draft.retention,
                onRetentionChange = draftViewModel::updateRetention,
                useRawTextAsCopyTarget = draft.useRawTextAsCopyTarget,
                onUseRawTextChange = draftViewModel::updateUseRawText,
                stagedImageFile = draft.stagedImageFile,
                isImportingImage = draft.isImportingImage,
                isSaving = draft.isSaving,
                errorMessage = draft.errorMessage,
                showPasteButton = true,
                onPasteClick = {
                    draftViewModel.appendPastedText(ClipboardHelper.readPlainText(context))
                },
                showPickImageButton = true,
                onPickImageClick = {
                    try {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    } catch (_: ActivityNotFoundException) {
                        openDocLauncher.launch(arrayOf("image/*"))
                    }
                },
                onRemoveImageClick = draftViewModel::removeOrAbandonImage,
                onDismiss = onDismiss,
                onSaveClick = { draftViewModel.save(isEncrypted = isEncrypted, onSuccess = onSaved) },
                remark = draft.remark,
                onRemarkChange = draftViewModel::updateRemark,
                existingRemarks = existingRemarks,
                saveEnabledOverride = draft.canSave,
                retentionOptions = if (isEncrypted) {
                    listOf(
                        RetentionPolicy.KEEP,
                        RetentionPolicy.HOURS_24,
                        RetentionPolicy.DAYS_3,
                        RetentionPolicy.DAYS_7
                    )
                } else {
                    RetentionPolicy.entries
                }
            )

            if (draft.imageImportFailed && draft.text.isNotBlank()) {
                TextButton(
                    onClick = draftViewModel::removeOrAbandonImage,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 10.dp)
                        .heightIn(min = 48.dp)
                ) {
                    Text("不存图片，只存文字")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemDetailSheet(
    item: StowItem,
    isWidgetShortcut: Boolean,
    nowMillis: Long,
    attachmentFile: File?,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onViewImage: () -> Unit,
    onEdit: () -> Unit,
    onComplete: () -> Unit,
    onRestore: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val colors = LocalStowColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KindPill(kind = item.kind)
                    if (isWidgetShortcut) {
                        Text(
                            text = "桌面卡片",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = if (item.status == ItemStatus.ACTIVE) {
                        TimeFormatters.formatRemaining(item.expiresAt, nowMillis)
                    } else {
                        TimeFormatters.formatShortDateTime(item.completedAt ?: item.archivedAt ?: item.updatedAt)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
            }

            val normalizedRemark = normalizeRemark(item.remark)
            if (normalizedRemark != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "备注",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    RemarkBadge(remark = normalizedRemark)
                }
            }

            val copyable = item.copyableText()
            if (!copyable.isNullOrBlank()) {
                Text(
                    text = if (!item.useRawTextAsCopyTarget && !item.primaryValue.isNullOrBlank()) {
                        "复制内容"
                    } else {
                        "内容"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Text(
                    text = copyable,
                    style = if (item.kind == ItemKind.PICKUP_CODE || item.kind == ItemKind.PARKING) {
                        MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 26.sp,
                            lineHeight = 34.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        )
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                    color = colors.textPrimary
                )
            }

            if (item.rawText.isNotBlank() && item.rawText != copyable) {
                Text(
                    text = "原文",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.subtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.rawText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (item.imageFileName != null) {
                LocalImagePreview(
                    file = attachmentFile,
                    contentDescription = "暂放图片",
                    maxEdgePx = 1024,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onViewImage)
                )
            }

            if (item.isEncrypted || item.status == ItemStatus.ACTIVE) {
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 44.dp)
                ) {
                    Text("编辑内容与备注")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!copyable.isNullOrBlank()) {
                    Button(
                        onClick = onCopy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("复制")
                    }
                }
                if (item.isEncrypted) {
                    OutlinedButton(
                        onClick = onRequestDelete,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.dangerTint.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerTint),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("删除")
                    }
                } else if (item.status == ItemStatus.ACTIVE) {
                    OutlinedButton(
                        onClick = onComplete,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("收走")
                    }
                } else {
                    OutlinedButton(
                        onClick = onRestore,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("恢复待用")
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenImageDialog(
    file: File?,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss)
        ) {
            LocalImagePreview(
                file = file,
                contentDescription = "查看大图",
                maxEdgePx = 2048,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            )
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 44.dp, end = 16.dp)
                    .size(48.dp)
                    .clickable(onClick = onDismiss)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "关闭大图",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun EditItemTextDialog(
    item: StowItem,
    existingRemarks: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean) -> Unit
) {
    var text by rememberSaveable(item.id) { mutableStateOf(item.rawText) }
    var remark by rememberSaveable(item.id) { mutableStateOf(item.remark.orEmpty()) }
    var useRaw by rememberSaveable(item.id) { mutableStateOf(item.useRawTextAsCopyTarget) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("编辑内容与备注") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("内容") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                RemarkInputSection(
                    remark = remark,
                    onRemarkChange = { remark = it },
                    existingRemarks = existingRemarks
                )
                TextButton(
                    onClick = { useRaw = !useRaw },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (useRaw) "当前按原文复制 · 点此改用自动提取" else "当前复制提取结果 · 点此改按原文")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text, remark, useRaw) },
                enabled = text.isNotBlank() || item.imageFileName != null
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsBottomSheet(
    defaultRetention: RetentionPolicy,
    archiveRetention: ArchiveRetentionPolicy,
    isLockEnabled: Boolean,
    isVaultUnlocked: Boolean,
    onRetentionSelect: (RetentionPolicy) -> Unit,
    onArchiveRetentionSelect: (ArchiveRetentionPolicy) -> Unit,
    onSetupLock: () -> Unit,
    onChangePassword: () -> Unit,
    onChangeSecurityQuestions: () -> Unit,
    onLockNow: () -> Unit,
    onDisableLock: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalStowColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "设置",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )

            // 加密暂放区设置区块
            Text(
                text = "加密暂放区",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.subtleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isLockEnabled) "加密暂放区已开启" else "加密暂放区未开启",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (isLockEnabled) {
                                    "访问、添加和删除加密区内容需要输入密码；支持 3 个密保问题重置密码。"
                                } else {
                                    "单独划出一块加密空间，访问、添加和删除都需要输入密码，进入软件本身不用输密码。"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    if (!isLockEnabled) {
                        Button(
                            onClick = onSetupLock,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("开启加密暂放区")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onChangePassword,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("改密码")
                            }
                            OutlinedButton(
                                onClick = onChangeSecurityQuestions,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("改密保")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isVaultUnlocked) {
                                OutlinedButton(
                                    onClick = onLockNow,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("立即上锁")
                                }
                            }
                            OutlinedButton(
                                onClick = onDisableLock,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, colors.dangerTint.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.dangerTint),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("关闭加密区")
                            }
                        }
                    }
                }
            }

            Text(
                text = "默认保留时间（加密区默认一直保留）",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RetentionPolicy.entries.forEach { policy ->
                    val selected = defaultRetention == policy
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else colors.subtleSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onRetentionSelect(policy) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(policy.label, color = colors.textPrimary)
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "已选中",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "已收走默认回收时间",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArchiveRetentionPolicy.entries.forEach { policy ->
                    val selected = archiveRetention == policy
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else colors.subtleSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onArchiveRetentionSelect(policy) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (policy == ArchiveRetentionPolicy.NEVER) {
                                    policy.label
                                } else {
                                    "满 ${policy.label}后自动彻底删除"
                                },
                                color = colors.textPrimary
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "已选中",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.subtleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "关于隐私与存储",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "这个应用没有联网权限，所有内容只存在本机，也不参与系统云备份。\n" +
                            "不会后台读你的剪贴板、短信或其他应用通知。\n" +
                            "到期的条目会先移进「已收走」，满你设定的回收时间（默认 7 天）后自动彻底删除，你也可以在设置里改为不自动删除。\n" +
                            "平时在其他应用里点「分享 → 存入暂放」就能快速存进来，也可以在桌面添加 4×2 快捷卡片。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "暂放 Stow v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

private fun matchesQuery(item: StowItem, lowerQuery: String): Boolean {
    if (lowerQuery.isEmpty()) return true
    return item.rawText.lowercase().contains(lowerQuery) ||
        (item.primaryValue?.lowercase()?.contains(lowerQuery) == true) ||
        (item.secondaryHint?.lowercase()?.contains(lowerQuery) == true) ||
        (item.remark?.lowercase()?.contains(lowerQuery) == true) ||
        item.kind.label.contains(lowerQuery)
}
