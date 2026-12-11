package app.zanfang.stow.ui.sheets.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.AppLockStore
import app.zanfang.stow.data.MIN_PASSWORD_LENGTH
import app.zanfang.stow.data.REQUIRED_SECURITY_QUESTION_COUNT
import app.zanfang.stow.data.SecurityQuestionInput
import app.zanfang.stow.ui.components.StowPrimaryButton
import app.zanfang.stow.ui.components.StowSecondaryButton
import app.zanfang.stow.ui.components.StowSheetScaffold
import app.zanfang.stow.ui.theme.StowSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 首次开启：先设密码，再设 3 个可自定义（或点选推荐）的密保问题。
 */
@Composable
fun SetupAppLockSheet(
    appLockStore: AppLockStore,
    onDismiss: () -> Unit,
    onCompleted: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var step by rememberSaveable { mutableIntStateOf(1) }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val questions = remember { mutableStateListOf("", "", "") }
    val answers = remember { mutableStateListOf("", "", "") }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    fun goToStepTwo() {
        val error = validateNewPasswordPair(password, confirmPassword)
        if (error != null) {
            errorMessage = error
        } else {
            errorMessage = null
            step = 2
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
                title = if (step == 1) "设置加密区密码（1/2）" else "设置 3 个密保问题（2/2）",
                subtitle = if (step == 1) {
                    "开启后，访问、添加或删除加密暂放区的内容都需要先输入密码；打开软件本身不需要密码。"
                } else {
                    "忘记密码时，答对这 3 个问题就能重设密码。可以直接自己写问题，也可以点「选推荐问题」快速填入。"
                }
            )

            if (!errorMessage.isNullOrBlank()) {
                ErrorBanner(errorMessage!!)
            }

            if (step == 1) {
                PasswordTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = "密码（至少 $MIN_PASSWORD_LENGTH 位）",
                    visible = passwordVisible,
                    onToggleVisible = { passwordVisible = !passwordVisible },
                    imeAction = ImeAction.Next,
                    onDone = {}
                )
                PasswordTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMessage = null
                    },
                    label = "再输一次密码",
                    visible = passwordVisible,
                    onToggleVisible = { passwordVisible = !passwordVisible },
                    imeAction = ImeAction.Done,
                    onDone = ::goToStepTwo
                )
                Spacer(modifier = Modifier.height(4.dp))
                StowPrimaryButton(text = "下一步：设密保问题", onClick = ::goToStepTwo)
            } else {
                SecurityQuestionsEditor(
                    questions = questions,
                    answers = answers,
                    onChanged = { errorMessage = null }
                )

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StowSpacing.sm)
                ) {
                    StowSecondaryButton(
                        text = "上一步",
                        onClick = {
                            if (!isBusy) {
                                errorMessage = null
                                step = 1
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = StowSpacing.primaryButtonHeight)
                    )
                    StowPrimaryButton(
                        text = "完成并开启",
                        busy = isBusy,
                        busyText = "保存中…",
                        onClick = {
                            val inputs = (0 until REQUIRED_SECURITY_QUESTION_COUNT).map { index ->
                                SecurityQuestionInput(questions[index], answers[index])
                            }
                            val error = validateSecurityQuestionInputs(inputs)
                            if (error != null) {
                                errorMessage = error
                                return@StowPrimaryButton
                            }
                            isBusy = true
                            errorMessage = null
                            val passwordSnapshot = password
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.Default) {
                                        appLockStore.enableLock(passwordSnapshot, inputs)
                                    }
                                }.onSuccess {
                                    isBusy = false
                                    onCompleted()
                                }.onFailure { throwable ->
                                    isBusy = false
                                    errorMessage = throwable.message ?: "保存失败，请重试"
                                }
                            }
                        },
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }
        }
    }
}
