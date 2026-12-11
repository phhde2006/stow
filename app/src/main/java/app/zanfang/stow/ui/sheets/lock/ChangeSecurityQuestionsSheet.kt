package app.zanfang.stow.ui.sheets.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import app.zanfang.stow.data.PRESET_SECURITY_QUESTIONS
import app.zanfang.stow.data.REQUIRED_SECURITY_QUESTION_COUNT
import app.zanfang.stow.data.SecurityQuestionInput
import app.zanfang.stow.ui.components.StowSheetScaffold
import app.zanfang.stow.ui.theme.StowSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChangeSecurityQuestionsSheet(
    config: AppLockConfig,
    appLockStore: AppLockStore,
    onDismiss: () -> Unit,
    onCompleted: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var verified by rememberSaveable { mutableStateOf(false) }
    var currentPassword by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }

    val questions = remember {
        mutableStateListOf(
            config.questions.getOrNull(0)?.question ?: PRESET_SECURITY_QUESTIONS[0],
            config.questions.getOrNull(1)?.question ?: PRESET_SECURITY_QUESTIONS[1],
            config.questions.getOrNull(2)?.question ?: PRESET_SECURITY_QUESTIONS[2]
        )
    }
    val answers = remember { mutableStateListOf("", "", "") }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    fun save() {
        val inputs = (0 until REQUIRED_SECURITY_QUESTION_COUNT).map { index ->
            SecurityQuestionInput(questions[index], answers[index])
        }
        val error = validateSecurityQuestionInputs(inputs)
        if (error != null) {
            errorMessage = error
            return
        }
        isBusy = true
        errorMessage = null
        scope.launch {
            runCatching {
                withContext(Dispatchers.Default) {
                    appLockStore.updateSecurityQuestions(inputs)
                }
            }.onSuccess {
                isBusy = false
                onCompleted()
            }.onFailure { throwable ->
                isBusy = false
                errorMessage = throwable.message ?: "保存失败，请重试"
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
                title = if (!verified) "验证当前密码" else "重新设置 3 个密保问题",
                subtitle = if (!verified) {
                    "修改密保前，先输一下当前密码。"
                } else {
                    "保存后会覆盖原来的 3 个密保问题和答案。"
                }
            )

            if (!errorMessage.isNullOrBlank()) {
                ErrorBanner(errorMessage!!)
            }

            if (!verified) {
                PasswordTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; errorMessage = null },
                    label = "当前密码",
                    visible = visible,
                    onToggleVisible = { visible = !visible },
                    imeAction = ImeAction.Done,
                    onDone = {}
                )
                BusyPrimaryButton(
                    text = "下一步",
                    busyText = "验证中…",
                    isBusy = isBusy,
                    enabled = currentPassword.isNotEmpty(),
                    onClick = {
                        isBusy = true
                        errorMessage = null
                        val snapshot = currentPassword
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) {
                                AppLockCrypto.verifyPassword(config, snapshot)
                            }
                            isBusy = false
                            if (ok) {
                                verified = true
                            } else {
                                errorMessage = "当前密码不对"
                            }
                        }
                    }
                )
            } else {
                SecurityQuestionsEditor(
                    questions = questions,
                    answers = answers,
                    onChanged = { errorMessage = null }
                )

                BusyPrimaryButton(
                    text = "保存密保",
                    busyText = "保存中…",
                    isBusy = isBusy,
                    enabled = true,
                    onClick = ::save
                )
            }
        }
    }
}
