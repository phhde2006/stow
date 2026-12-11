package app.zanfang.stow.ui.sheets.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.PRESET_SECURITY_QUESTIONS
import app.zanfang.stow.data.REQUIRED_SECURITY_QUESTION_COUNT
import app.zanfang.stow.ui.components.StowPrimaryButton
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing

@Composable
internal fun PasswordTextField(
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
        shape = StowShape.fieldShape,
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    imageVector = if (visible) {
                        Icons.Outlined.VisibilityOff
                    } else {
                        Icons.Outlined.Visibility
                    },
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
internal fun ErrorBanner(message: String) {
    val colors = LocalStowColors.current
    Surface(
        shape = StowShape.mediumShape,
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
internal fun BusyPrimaryButton(
    text: String,
    busyText: String,
    isBusy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    StowPrimaryButton(
        text = text,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        busy = isBusy,
        busyText = busyText
    )
}

@Composable
internal fun SecurityQuestionsEditor(
    questions: MutableList<String>,
    answers: MutableList<String>,
    onChanged: () -> Unit
) {
    val colors = LocalStowColors.current

    Column(verticalArrangement = Arrangement.spacedBy(StowSpacing.md)) {
        for (index in 0 until REQUIRED_SECURITY_QUESTION_COUNT) {
            var presetMenuExpanded by remember { mutableStateOf(false) }

            Surface(
                shape = StowShape.fieldShape,
                color = colors.subtleSurface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(StowSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(StowSpacing.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "密保问题 ${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary
                        )
                        Box {
                            TextButton(
                                onClick = { presetMenuExpanded = true },
                                modifier = Modifier.heightIn(min = StowSpacing.minTouch)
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
                                            questions[index] = preset
                                            presetMenuExpanded = false
                                            onChanged()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = questions[index],
                        onValueChange = {
                            questions[index] = it
                            onChanged()
                        },
                        placeholder = { Text("输入自定义密保问题", color = colors.textSecondary) },
                        singleLine = true,
                        trailingIcon = {
                            if (questions[index].isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        questions[index] = ""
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
                        shape = StowShape.mediumShape,
                        colors = lockTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = answers[index],
                        onValueChange = {
                            answers[index] = it
                            onChanged()
                        },
                        placeholder = { Text("输入你的答案", color = colors.textSecondary) },
                        singleLine = true,
                        shape = StowShape.mediumShape,
                        colors = lockTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
internal fun lockTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = LocalStowColors.current.borderStrong,
    focusedContainerColor = LocalStowColors.current.cardSurface,
    unfocusedContainerColor = LocalStowColors.current.cardSurface
)

@Composable
internal fun LockSheetHeader(title: String, subtitle: String) {
    val colors = LocalStowColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
    }
}

