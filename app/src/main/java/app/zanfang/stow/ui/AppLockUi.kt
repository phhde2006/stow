package app.zanfang.stow.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.AppLockConfig
import app.zanfang.stow.data.AppLockCrypto
import app.zanfang.stow.data.AppLockStore
import app.zanfang.stow.data.MIN_PASSWORD_LENGTH
import app.zanfang.stow.data.PRESET_SECURITY_QUESTIONS
import app.zanfang.stow.data.REQUIRED_SECURITY_QUESTION_COUNT
import app.zanfang.stow.data.SecurityQuestionInput
import app.zanfang.stow.ui.theme.LocalStowColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class LockGateMode {
    UNLOCK,
    RESET_VERIFY_QUESTIONS,
    RESET_NEW_PASSWORD
}

/**
 * 加密暂放区解锁卡片（嵌入在「加密区」Tab 内）：
 * - 支持密码解锁；
 * - 支持「忘记密码」后回答 3 个密保问题重置密码。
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
        val pwdSnapshot = password
        scope.launch {
            val ok = withContext(Dispatchers.Default) {
                AppLockCrypto.verifyPassword(config, pwdSnapshot)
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
        val pwdSnapshot = newPassword
        scope.launch {
            runCatching {
                withContext(Dispatchers.Default) {
                    appLockStore.updatePassword(pwdSnapshot)
                }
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
            .padding(top = 24.dp, bottom = 24.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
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
                    Column {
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
                                .heightIn(min = 48.dp)
                        ) {
                            Text("忘记密码？用密保重置")
                        }
                    }

                    LockGateMode.RESET_VERIFY_QUESTIONS -> {
                        val qs = config.questions
                        val answerValues = listOf(answer1, answer2, answer3)
                        val answerSetters = listOf<(String) -> Unit>(
                            { answer1 = it; errorMessage = null },
                            { answer2 = it; errorMessage = null },
                            { answer3 = it; errorMessage = null }
                        )

                        qs.take(REQUIRED_SECURITY_QUESTION_COUNT).forEachIndexed { index, entry ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "问题 ${index + 1}：${entry.question}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary
                                )
                                OutlinedTextField(
                                    value = answerValues[index],
                                    onValueChange = answerSetters[index],
                                    placeholder = { Text("输入答案", color = colors.textSecondary) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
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
                                .heightIn(min = 48.dp)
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
                                .heightIn(min = 48.dp)
                        ) {
                            Text("取消")
                        }
                    }
                }
            }
        }
    }
}

/**
 * 首次开启应用锁：设置密码 + 3 个密保问题与答案。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupAppLockSheet(
    appLockStore: AppLockStore,
    onDismiss: () -> Unit,
    onCompleted: () -> Unit
) {
    val colors = LocalStowColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var step by rememberSaveable { mutableIntStateOf(1) }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val questions = remember {
        mutableStateListOf("", "", "")
    }
    val answers = remember { mutableStateListOf("", "", "") }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (step == 1) "设置加密区密码（1/2）" else "设置 3 个密保问题（2/2）",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = if (step == 1) {
                    "开启后，访问、添加或删除加密暂放区的内容都需要先输入密码；打开软件本身不需要密码。"
                } else {
                    "忘记密码时，答对这 3 个问题就能重设密码。可以直接自己写问题，也可以点「选推荐问题」快速填入。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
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
                    onDone = {
                        val err = validateNewPasswordPair(password, confirmPassword)
                        if (err != null) {
                            errorMessage = err
                        } else {
                            errorMessage = null
                            step = 2
                        }
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        val err = validateNewPasswordPair(password, confirmPassword)
                        if (err != null) {
                            errorMessage = err
                        } else {
                            errorMessage = null
                            step = 2
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Text("下一步：设密保问题")
                }
            } else {
                SecurityQuestionsEditor(
                    questions = questions,
                    answers = answers,
                    onChanged = { errorMessage = null }
                )

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!isBusy) {
                                errorMessage = null
                                step = 1
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                    ) {
                        Text("上一步")
                    }
                    BusyPrimaryButton(
                        text = "完成并开启",
                        busyText = "保存中…",
                        isBusy = isBusy,
                        enabled = true,
                        modifier = Modifier.weight(1.4f),
                        onClick = {
                            val inputs = (0 until REQUIRED_SECURITY_QUESTION_COUNT).map { idx ->
                                SecurityQuestionInput(questions[idx], answers[idx])
                            }
                            val err = validateSecurityQuestionInputs(inputs)
                            if (err != null) {
                                errorMessage = err
                                return@BusyPrimaryButton
                            }
                            isBusy = true
                            errorMessage = null
                            val pwdSnapshot = password
                            scope.launch {
                                runCatching {
                                    withContext(Dispatchers.Default) {
                                        appLockStore.enableLock(pwdSnapshot, inputs)
                                    }
                                }.onSuccess {
                                    isBusy = false
                                    onCompleted()
                                }.onFailure { e ->
                                    isBusy = false
                                    errorMessage = e.message ?: "保存失败，请重试"
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

/**
 * 修改密码（校验当前密码 -> 设置新密码）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordSheet(
    config: AppLockConfig,
    appLockStore: AppLockStore,
    onDismiss: () -> Unit,
    onCompleted: () -> Unit
) {
    val colors = LocalStowColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var oldPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "修改密码",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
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
                onDone = {}
            )

            BusyPrimaryButton(
                text = "保存新密码",
                busyText = "保存中…",
                isBusy = isBusy,
                enabled = oldPassword.isNotEmpty() && newPassword.isNotEmpty() && confirmPassword.isNotEmpty(),
                onClick = {
                    val err = validateNewPasswordPair(newPassword, confirmPassword)
                    if (err != null) {
                        errorMessage = err
                        return@BusyPrimaryButton
                    }
                    isBusy = true
                    errorMessage = null
                    val oldSnap = oldPassword
                    val newSnap = newPassword
                    scope.launch {
                        val oldOk = withContext(Dispatchers.Default) {
                            AppLockCrypto.verifyPassword(config, oldSnap)
                        }
                        if (!oldOk) {
                            isBusy = false
                            errorMessage = "当前密码不对"
                            return@launch
                        }
                        runCatching {
                            withContext(Dispatchers.Default) {
                                appLockStore.updatePassword(newSnap)
                            }
                        }.onSuccess {
                            isBusy = false
                            onCompleted()
                        }.onFailure {
                            isBusy = false
                            errorMessage = "保存失败，请重试"
                        }
                    }
                }
            )
        }
    }
}

/**
 * 修改 3 个密保问题（先校验当前密码）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeSecurityQuestionsSheet(
    config: AppLockConfig,
    appLockStore: AppLockStore,
    onDismiss: () -> Unit,
    onCompleted: () -> Unit
) {
    val colors = LocalStowColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (!verified) "验证当前密码" else "重新设置 3 个密保问题",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = if (!verified) {
                    "修改密保前，先输一下当前密码。"
                } else {
                    "保存后会覆盖原来的 3 个密保问题和答案。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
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
                        val pwdSnap = currentPassword
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) {
                                AppLockCrypto.verifyPassword(config, pwdSnap)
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
                    onClick = {
                        val inputs = (0 until REQUIRED_SECURITY_QUESTION_COUNT).map { idx ->
                            SecurityQuestionInput(questions[idx], answers[idx])
                        }
                        val err = validateSecurityQuestionInputs(inputs)
                        if (err != null) {
                            errorMessage = err
                            return@BusyPrimaryButton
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
                            }.onFailure { e ->
                                isBusy = false
                                errorMessage = e.message ?: "保存失败，请重试"
                            }
                        }
                    }
                )
            }
        }
    }
}

/**
 * 关闭加密暂放区二次确认（需验证当前密码，并清理加密内容）。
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
        shape = RoundedCornerShape(24.dp),
        title = { Text("关闭加密暂放区？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (encryptedItemCount > 0) {
                        "关闭后会清除密码、密保问题，加密暂放区里的 $encryptedItemCount 条内容也会一并删除，无法恢复。"
                    } else {
                        "关闭后会清除密码和密保问题。"
                    },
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
                    val pwdSnap = password
                    scope.launch {
                        val ok = withContext(Dispatchers.Default) {
                            AppLockCrypto.verifyPassword(config, pwdSnap)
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.dangerTint,
                    contentColor = Color.White
                )
            ) {
                Text(if (isBusy) "处理中…" else "确认关闭")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { if (!isBusy) onDismiss() }
            ) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun SecurityQuestionsEditor(
    questions: MutableList<String>,
    answers: MutableList<String>,
    onChanged: () -> Unit
) {
    val colors = LocalStowColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        for (idx in 0 until REQUIRED_SECURITY_QUESTION_COUNT) {
            var presetMenuExpanded by remember { mutableStateOf(false) }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.subtleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "密保问题 ${idx + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary
                        )
                        Box {
                            TextButton(
                                onClick = { presetMenuExpanded = true },
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text("选推荐问题")
                                Icon(
                                    imageVector = Icons.Outlined.ArrowDropDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = presetMenuExpanded,
                                onDismissRequest = { presetMenuExpanded = false }
                            ) {
                                PRESET_SECURITY_QUESTIONS.forEach { preset ->
                                    DropdownMenuItem(
                                        text = { Text(preset) },
                                        onClick = {
                                            questions[idx] = preset
                                            presetMenuExpanded = false
                                            onChanged()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = questions[idx],
                        onValueChange = {
                            questions[idx] = it
                            onChanged()
                        },
                        placeholder = { Text("输入自定义密保问题", color = colors.textSecondary) },
                        singleLine = true,
                        trailingIcon = {
                            if (questions[idx].isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        questions[idx] = ""
                                        onChanged()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "清空问题",
                                        tint = colors.textSecondary
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = lockTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = answers[idx],
                        onValueChange = {
                            answers[idx] = it
                            onChanged()
                        },
                        placeholder = { Text("输入你的答案", color = colors.textSecondary) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = lockTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun PasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    imeAction: ImeAction,
    onDone: () -> Unit
) {
    val colors = LocalStowColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (visible) "隐藏密码" else "显示密码",
                    tint = colors.textSecondary
                )
            }
        },
        colors = lockTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ErrorBanner(message: String) {
    val colors = LocalStowColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.dangerContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = colors.dangerTint,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun BusyPrimaryButton(
    text: String,
    busyText: String,
    isBusy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isBusy,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(busyText)
        } else {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun lockTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = LocalStowColors.current.cardBorder,
    focusedContainerColor = LocalStowColors.current.cardSurface,
    unfocusedContainerColor = LocalStowColors.current.cardSurface
)

private fun validateNewPasswordPair(password: String, confirm: String): String? {
    if (password.length < MIN_PASSWORD_LENGTH) {
        return "密码至少需要 $MIN_PASSWORD_LENGTH 位"
    }
    if (password != confirm) {
        return "两次输入的密码不一致"
    }
    return null
}

private fun validateSecurityQuestionInputs(inputs: List<SecurityQuestionInput>): String? {
    if (inputs.size != REQUIRED_SECURITY_QUESTION_COUNT) {
        return "请完整填写 $REQUIRED_SECURITY_QUESTION_COUNT 个密保问题"
    }
    val trimmedQuestions = inputs.map { it.question.trim() }
    if (trimmedQuestions.any { it.isEmpty() }) {
        return "密保问题不能为空"
    }
    if (trimmedQuestions.distinct().size != REQUIRED_SECURITY_QUESTION_COUNT) {
        return "三个密保问题不能重复"
    }
    if (inputs.any { it.answer.trim().isEmpty() }) {
        return "三个问题的答案都要填"
    }
    return null
}
