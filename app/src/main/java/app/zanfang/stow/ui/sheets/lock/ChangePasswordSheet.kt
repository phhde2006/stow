package app.zanfang.stow.ui.sheets.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import app.zanfang.stow.data.AppLockConfig
import app.zanfang.stow.data.AppLockCrypto
import app.zanfang.stow.data.AppLockStore
import app.zanfang.stow.data.MIN_PASSWORD_LENGTH
import app.zanfang.stow.ui.components.StowSheetScaffold
import app.zanfang.stow.ui.theme.StowSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChangePasswordSheet(
    config: AppLockConfig,
    appLockStore: AppLockStore,
    onDismiss: () -> Unit,
    onCompleted: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var oldPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    fun submit() {
        val error = validateNewPasswordPair(newPassword, confirmPassword)
        if (error != null) {
            errorMessage = error
            return
        }
        isBusy = true
        errorMessage = null
        val oldSnapshot = oldPassword
        val newSnapshot = newPassword
        scope.launch {
            val oldOk = withContext(Dispatchers.Default) {
                AppLockCrypto.verifyPassword(config, oldSnapshot)
            }
            if (!oldOk) {
                isBusy = false
                errorMessage = "当前密码不对"
                return@launch
            }
            runCatching {
                withContext(Dispatchers.Default) { appLockStore.updatePassword(newSnapshot) }
            }.onSuccess {
                isBusy = false
                onCompleted()
            }.onFailure {
                isBusy = false
                errorMessage = "保存失败，请重试"
            }
        }
    }

    StowSheetScaffold(onDismiss = { if (!isBusy) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StowSpacing.xl)
                .padding(bottom = StowSpacing.xxl)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(StowSpacing.md)
        ) {
            LockSheetHeader(
                title = "修改密码",
                subtitle = "改完以后，访问加密区就用新密码。"
            )

            if (!errorMessage.isNullOrBlank()) {
                ErrorBanner(errorMessage!!)
            }

            PasswordTextField(
                value = oldPassword,
                onValueChange = { oldPassword = it; errorMessage = null },
                label = "当前密码",
                visible = visible,
                onToggleVisible = { visible = !visible },
                imeAction = ImeAction.Next,
                onDone = {}
            )
            PasswordTextField(
                value = newPassword,
                onValueChange = { newPassword = it; errorMessage = null },
                label = "新密码（至少 $MIN_PASSWORD_LENGTH 位）",
                visible = visible,
                onToggleVisible = { visible = !visible },
                imeAction = ImeAction.Next,
                onDone = {}
            )
            PasswordTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; errorMessage = null },
                label = "再输一次新密码",
                visible = visible,
                onToggleVisible = { visible = !visible },
                imeAction = ImeAction.Done,
                onDone = ::submit
            )

            BusyPrimaryButton(
                text = "保存新密码",
                busyText = "保存中…",
                isBusy = isBusy,
                enabled = oldPassword.isNotEmpty() &&
                    newPassword.isNotEmpty() &&
                    confirmPassword.isNotEmpty(),
                onClick = ::submit
            )
        }
    }
}
