package app.zanfang.stow.ui.sheets.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import app.zanfang.stow.data.AppLockConfig
import app.zanfang.stow.data.AppLockCrypto
import app.zanfang.stow.data.AppLockStore
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 关闭加密区：必须验证当前密码，并明确告知加密内容会一并删除。
 */
@Composable
fun DisableAppLockDialog(
    config: AppLockConfig,
    encryptedItemCount: Int,
    appLockStore: AppLockStore,
    onClearEncryptedItems: suspend () -> Boolean,
    onDismiss: () -> Unit,
    onDisabled: () -> Unit
) {
    val colors = LocalStowColors.current
    val scope = rememberCoroutineScope()

    var password by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        shape = RoundedCornerShape(StowShape.card),
        title = { Text("关闭加密暂放区？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(StowSpacing.sm)) {
                Text(
                    text = if (encryptedItemCount > 0) {
                        "关闭后会清除密码、密保问题，加密暂放区里的 $encryptedItemCount 条内容也会一并删除，无法恢复。"
                    } else {
                        "关闭后会清除密码和密保问题。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                if (!errorMessage.isNullOrBlank()) {
                    ErrorBanner(errorMessage!!)
                }
                PasswordTextField(
                    value = password,
                    onValueChange = { password = it; errorMessage = null },
                    label = "输入当前密码确认",
                    visible = visible,
                    onToggleVisible = { visible = !visible },
                    imeAction = ImeAction.Done,
                    onDone = {}
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isBusy) return@Button
                    isBusy = true
                    errorMessage = null
                    val snapshot = password
                    scope.launch {
                        val ok = withContext(Dispatchers.Default) {
                            AppLockCrypto.verifyPassword(config, snapshot)
                        }
                        if (!ok) {
                            isBusy = false
                            errorMessage = "当前密码不对"
                            return@launch
                        }
                        val cleared = onClearEncryptedItems()
                        if (!cleared) {
                            isBusy = false
                            errorMessage = "清理加密内容失败，请重试"
                            return@launch
                        }
                        runCatching {
                            appLockStore.disableLock()
                        }.onSuccess {
                            isBusy = false
                            onDisabled()
                        }.onFailure {
                            isBusy = false
                            errorMessage = "操作失败，请重试"
                        }
                    }
                },
                enabled = !isBusy && password.isNotEmpty(),
                shape = StowShape.fieldShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(if (isBusy) "处理中…" else "确认关闭")
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!isBusy) onDismiss() }) {
                Text("取消")
            }
        }
    )
}
