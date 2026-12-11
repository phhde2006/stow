package app.zanfang.stow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.AppLockConfig
import app.zanfang.stow.data.AppLockStore
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.domain.RemarkFilter
import app.zanfang.stow.ui.components.ActiveItemCard
import app.zanfang.stow.ui.components.EmptyStateView
import app.zanfang.stow.ui.components.ItemActions
import app.zanfang.stow.ui.components.MetaText
import app.zanfang.stow.ui.components.RemarkFilterAndGroupBar
import app.zanfang.stow.ui.components.RemarkGroupHeader
import app.zanfang.stow.ui.components.StowPrimaryButton
import app.zanfang.stow.ui.sheets.lock.VaultUnlockCard
import app.zanfang.stow.ui.state.ActiveSection
import app.zanfang.stow.ui.state.MainTab
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing
import java.io.File

/**
 * 加密区：未开启 → 说明；已开启未解锁 → 门禁；已解锁 → 列表。
 * 三段之间不做任何数据交叉，锁定期间列表数据源为空。
 */
@Composable
fun VaultTabContent(
    section: ActiveSection,
    query: String,
    isGrouped: Boolean,
    collapsedGroups: Set<String>,
    nowMillis: Long,
    isVaultUnlocked: Boolean,
    isConfigured: Boolean,
    lockConfig: AppLockConfig,
    appLockStore: AppLockStore,
    listState: LazyListState,
    actions: ItemActions,
    attachmentFile: (StowItem) -> File?,
    onSelectFilter: (RemarkFilter) -> Unit,
    onToggleGrouped: () -> Unit,
    onToggleGroup: (String) -> Unit,
    onClearFilter: () -> Unit,
    onSetupLock: () -> Unit,
    onUnlocked: () -> Unit,
    onPasswordReset: () -> Unit,
    onLockNow: () -> Unit,
    onCreate: () -> Unit
) {
    when {
        !isConfigured -> VaultNotConfiguredView(onSetupClick = onSetupLock)

        !isVaultUnlocked -> VaultUnlockCard(
            config = lockConfig,
            appLockStore = appLockStore,
            onUnlocked = onUnlocked,
            onPasswordResetAndUnlocked = onPasswordReset
        )

        else -> {
            UnlockedBanner(onLockNow = onLockNow)
            Spacer(modifier = Modifier.height(StowSpacing.md))

            if (section.showRemarkBar) {
                RemarkFilterAndGroupBar(
                    model = section.categoryBar,
                    selectedFilter = section.effectiveFilter,
                    isGrouped = isGrouped,
                    onSelectFilter = onSelectFilter,
                    onToggleGrouped = onToggleGrouped
                )
                Spacer(modifier = Modifier.height(StowSpacing.md))
            }

            if (section.filtered.isEmpty()) {
                EmptyStateView(
                    tab = MainTab.VAULT,
                    hasSearchQuery = query.isNotEmpty(),
                    hasRemarkFilter = section.effectiveFilter != RemarkFilter.All,
                    onClearRemarkFilter = onClearFilter,
                    onCreateClick = onCreate
                )
                return
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = StowSpacing.listBottomInset),
                verticalArrangement = Arrangement.spacedBy(StowSpacing.listGap)
            ) {
                if (isGrouped) {
                    section.groups.forEach { group ->
                        item(key = "vault_header_${group.key}") {
                            RemarkGroupHeader(
                                group = group,
                                collapsed = group.key in collapsedGroups,
                                onToggleCollapse = { onToggleGroup(group.key) }
                            )
                        }
                        if (group.key !in collapsedGroups) {
                            items(group.items, key = { it.id }) { item ->
                                ActiveItemCard(
                                    item = item,
                                    isWidgetShortcut = false,
                                    isEncryptedCard = true,
                                    nowMillis = nowMillis,
                                    attachmentFile = attachmentFile(item),
                                    actions = actions,
                                    modifier = Modifier.animateItem()
                                )
                            }
                        }
                    }
                } else {
                    items(section.filtered, key = { it.id }) { item ->
                        ActiveItemCard(
                            item = item,
                            isWidgetShortcut = false,
                            isEncryptedCard = true,
                            nowMillis = nowMillis,
                            attachmentFile = attachmentFile(item),
                            actions = actions,
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnlockedBanner(onLockNow: () -> Unit) {
    val colors = LocalStowColors.current
    Surface(
        shape = StowShape.fieldShape,
        color = colors.subtleSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.LockOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            MetaText(text = "加密区已解锁 · 切出自动上锁", modifier = Modifier.weight(1f))
            TextButton(
                onClick = onLockNow,
                modifier = Modifier.heightIn(min = StowSpacing.minTouch)
            ) {
                Text("立即上锁", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun VaultNotConfiguredView(onSetupClick: () -> Unit) {
    val colors = LocalStowColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 60.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = StowShape.cardShape,
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = StowShape.fieldShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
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
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = onSetupClick,
                    shape = StowShape.fieldShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = StowSpacing.primaryButtonHeight)
                ) {
                    Text("开启加密暂放区", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
