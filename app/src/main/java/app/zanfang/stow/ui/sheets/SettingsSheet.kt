package app.zanfang.stow.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.zanfang.stow.BuildConfig
import app.zanfang.stow.data.ArchiveRetentionPolicy
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.ui.components.StowDangerButton
import app.zanfang.stow.ui.components.StowPrimaryButton
import app.zanfang.stow.ui.components.StowSecondaryButton
import app.zanfang.stow.ui.components.StowSectionLabel
import app.zanfang.stow.ui.components.StowSelectableRow
import app.zanfang.stow.ui.components.StowSheetScaffold
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing

/**
 * 设置：加密区、默认保留时间、已收走回收时间、隐私说明。
 * 每组一张内嵌卡，选项行统一 48dp 高。
 */
@Composable
fun SettingsSheet(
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

    StowSheetScaffold(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StowSpacing.xl)
                .padding(bottom = StowSpacing.xxl)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(StowSpacing.md)
        ) {
            Text(
                text = "设置",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )

            StowSectionLabel("加密暂放区")

            Surface(
                shape = StowShape.fieldShape,
                color = colors.subtleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(StowSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(StowSpacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isLockEnabled) "加密暂放区已开启" else "加密暂放区未开启",
                            style = MaterialTheme.typography.titleMedium,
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

                    if (!isLockEnabled) {
                        StowPrimaryButton(text = "开启加密暂放区", onClick = onSetupLock)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(StowSpacing.sm)
                        ) {
                            StowSecondaryButton(
                                text = "改密码",
                                onClick = onChangePassword,
                                modifier = Modifier.weight(1f)
                            )
                            StowSecondaryButton(
                                text = "改密保",
                                onClick = onChangeSecurityQuestions,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(StowSpacing.sm)
                        ) {
                            if (isVaultUnlocked) {
                                StowSecondaryButton(
                                    text = "立即上锁",
                                    onClick = onLockNow,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            StowDangerButton(
                                text = "关闭加密区",
                                onClick = onDisableLock,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            StowSectionLabel("默认保留时间（加密区默认一直保留）")

            Column(verticalArrangement = Arrangement.spacedBy(StowSpacing.sm)) {
                RetentionPolicy.entries.forEach { policy ->
                    StowSelectableRow(
                        label = policy.label,
                        selected = defaultRetention == policy,
                        onClick = { onRetentionSelect(policy) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            StowSectionLabel("已收走默认回收时间")

            Column(verticalArrangement = Arrangement.spacedBy(StowSpacing.sm)) {
                ArchiveRetentionPolicy.entries.forEach { policy ->
                    StowSelectableRow(
                        label = if (policy == ArchiveRetentionPolicy.NEVER) {
                            policy.label
                        } else {
                            "满 ${policy.label}后自动彻底删除"
                        },
                        selected = archiveRetention == policy,
                        onClick = { onArchiveRetentionSelect(policy) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Surface(
                shape = StowShape.fieldShape,
                color = colors.subtleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(StowSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "关于隐私与存储",
                        style = MaterialTheme.typography.titleMedium,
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
