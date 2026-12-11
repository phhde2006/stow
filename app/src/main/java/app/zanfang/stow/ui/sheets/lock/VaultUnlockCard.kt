package app.zanfang.stow.ui.sheets.lock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.AppLockConfig
import app.zanfang.stow.data.AppLockCrypto
import app.zanfang.stow.data.AppLockStore
import app.zanfang.stow.data.MIN_PASSWORD_LENGTH
import app.zanfang.stow.data.REQUIRED_SECURITY_QUESTION_COUNT
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LockGateMode {
    UNLOCK,
    RESET_VERIFY_QUESTIONS,
    RESET_NEW_PASSWORD
}

/**
 * 加密区门禁：密码解锁 → 忘记密码时答 3 个密保问题 → 重设密码。
 * 进入应用本身不需要密码，只有这里需要。
 */
@Composable
fun VaultUnlockCard(
    config: AppLockConfig,
    appLockStore: AppLockStore,
    onUnlocked: () -> Unit,
    onPasswordResetAndUnlocked: () -> Unit
) {
    val colors = LocalStowColors.current
    val scope = rememberCoroutineScope()

    var mode by rememberSaveable { mutableStateOf(LockGateMode.UNLOCK) }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    var answer1 by rememberSaveable { mutableStateOf("") }
    var answer2 by rememberSaveable { mutableStateOf("") }
    var answer3 by rememberSaveable { mutableStateOf("") }

    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmNewPassword by rememberSaveable { mutableStateOf("") }
    var newPasswordVisible by rememberSaveable { mutableStateOf(false) }

    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    fun submitUnlock() {
        if (isBusy) return
        if (password.isEmpty()) {
            errorMessage = "请先输入密码"
            return
        }
        isBusy = true
        errorMessage = null
        val snapshot = password
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                AppLockCrypto.verifyPassword(config, snapshot)
            }
            isBusy = false
            if (ok) {
                password = ""
                onUnlocked()
            } else {
                errorMessage = "密码不对，再试一次"
            }
        }
    }

    fun submitVerifyQuestions() {
        if (isBusy) return
        val answers = listOf(answer1, answer2, answer3)
        if (answers.any { it.isBlank() }) {
            errorMessage = "三个问题都需要填写答案"
            return
        }
        isBusy = true
        errorMessage = null
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                AppLockCrypto.verifySecurityAnswers(config, answers)
            }
            isBusy = false
            if (ok) {
                mode = LockGateMode.RESET_NEW_PASSWORD
                errorMessage = null
            } else {
                errorMessage = "有答案不对，请检查后再试"
            }
        }
    }

    fun submitResetPassword() {
        if (isBusy) return
        val validationError = validateNewPasswordPair(newPassword, confirmNewPassword)
        if (validationError != null) {
            errorMessage = validationError
            return
        }
        isBusy = true
        errorMessage = null
        val snapshot = newPassword
        scope.launch {
            runCatching {
                withContext(Dispatchers.Default) { appLockStore.updatePassword(snapshot) }
            }.onSuccess {
                isBusy = false
                password = ""
                answer1 = ""
                answer2 = ""
                answer3 = ""
                newPassword = ""
                confirmNewPassword = ""
                mode = LockGateMode.UNLOCK
                onPasswordResetAndUnlocked()
            }.onFailure {
                isBusy = false
                errorMessage = "保存新密码失败，请重试"
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(top = StowSpacing.xxl, bottom = StowSpacing.xxl),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            shape = StowShape.cardShape,
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(StowSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(StowSpacing.md)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StowSpacing.md)
                ) {
                    Surface(
                        shape = StowShape.fieldShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when (mode) {
                                LockGateMode.UNLOCK -> "加密暂放区已锁定"
                                LockGateMode.RESET_VERIFY_QUESTIONS -> "验证密保问题"
                                LockGateMode.RESET_NEW_PASSWORD -> "重设密码"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = when (mode) {
                                LockGateMode.UNLOCK -> "输入密码才能访问、添加或删除内容"
                                LockGateMode.RESET_VERIFY_QUESTIONS -> "答对全部 3 个密保问题即可重设密码"
                                LockGateMode.RESET_NEW_PASSWORD -> "密保已通过，请设置新密码"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    ErrorBanner(errorMessage!!)
                }

                when (mode) {
                    LockGateMode.UNLOCK -> {
                        PasswordTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorMessage = null
                            },
                            label = "密码",
                            visible = passwordVisible,
                            onToggleVisible = { passwordVisible = !passwordVisible },
                            imeAction = ImeAction.Done,
                            onDone = ::submitUnlock
                        )

                        BusyPrimaryButton(
                            text = "解锁",
                            busyText = "验证中…",
                            isBusy = isBusy,
                            enabled = password.isNotEmpty(),
                            onClick = ::submitUnlock
                        )

                        TextButton(
                            onClick = {
                                errorMessage = null
                                answer1 = ""
                                answer2 = ""
                                answer3 = ""
                                mode = LockGateMode.RESET_VERIFY_QUESTIONS
                            },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .heightIn(min = StowSpacing.minTouch)
                        ) {
                            Text("忘记密码？用密保重置")
                        }
                    }

                    LockGateMode.RESET_VERIFY_QUESTIONS -> {
                        val answerValues = listOf(answer1, answer2, answer3)
                        val answerSetters = listOf<(String) -> Unit>(
                            { answer1 = it; errorMessage = null },
                            { answer2 = it; errorMessage = null },
                            { answer3 = it; errorMessage = null }
                        )

                        config.questions.take(REQUIRED_SECURITY_QUESTION_COUNT)
                            .forEachIndexed { index, entry ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "问题 ${index + 1}：${entry.question}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary
                                    )
                                    OutlinedTextField(
                                        value = answerValues[index],
                                        onValueChange = answerSetters[index],
                                        placeholder = {
                                            Text("输入答案", color = colors.textSecondary)
                                        },
                                        singleLine = true,
                                        shape = StowShape.fieldShape,
                                        keyboardOptions = KeyboardOptions(
                                            imeAction = if (index == REQUIRED_SECURITY_QUESTION_COUNT - 1) {
                                                ImeAction.Done
                                            } else {
                                                ImeAction.Next
                                            }
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                if (index == REQUIRED_SECURITY_QUESTION_COUNT - 1) {
                                                    submitVerifyQuestions()
                                                }
                                            }
                                        ),
                                        colors = lockTextFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                        BusyPrimaryButton(
                            text = "验证密保",
                            busyText = "验证中…",
                            isBusy = isBusy,
                            enabled = answer1.isNotBlank() && answer2.isNotBlank() && answer3.isNotBlank(),
                            onClick = ::submitVerifyQuestions
                        )

                        TextButton(
                            onClick = {
                                errorMessage = null
                                mode = LockGateMode.UNLOCK
                            },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .heightIn(min = StowSpacing.minTouch)
                        ) {
                            Text("返回输入密码")
                        }
                    }

                    LockGateMode.RESET_NEW_PASSWORD -> {
                        PasswordTextField(
                            value = newPassword,
                            onValueChange = {
                                newPassword = it
                                errorMessage = null
                            },
                            label = "新密码（至少 $MIN_PASSWORD_LENGTH 位）",
                            visible = newPasswordVisible,
                            onToggleVisible = { newPasswordVisible = !newPasswordVisible },
                            imeAction = ImeAction.Next,
                            onDone = {}
                        )

                        PasswordTextField(
                            value = confirmNewPassword,
                            onValueChange = {
                                confirmNewPassword = it
                                errorMessage = null
                            },
                            label = "再输一次新密码",
                            visible = newPasswordVisible,
                            onToggleVisible = { newPasswordVisible = !newPasswordVisible },
                            imeAction = ImeAction.Done,
                            onDone = ::submitResetPassword
                        )

                        BusyPrimaryButton(
                            text = "保存新密码并进入",
                            busyText = "保存中…",
                            isBusy = isBusy,
                            enabled = newPassword.isNotEmpty() && confirmNewPassword.isNotEmpty(),
                            onClick = ::submitResetPassword
                        )

                        TextButton(
                            onClick = {
                                errorMessage = null
                                newPassword = ""
                                confirmNewPassword = ""
                                mode = LockGateMode.UNLOCK
                            },
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .heightIn(min = StowSpacing.minTouch)
                        ) {
                            Text("取消")
                        }
                    }
                }
            }
        }
    }
}
