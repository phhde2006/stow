package app.zanfang.stow.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.ui.components.RemarkInputSection
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing

/**
 * 编辑内容与备注：只改文本、备注和复制目标，不动图片与保留时间。
 */
@Composable
fun EditItemSheet(
    item: StowItem,
    existingRemarks: List<String>,
    onDismiss: () -> Unit,
    onSave: (text: String, remark: String, useRawTextAsCopyTarget: Boolean) -> Unit
) {
    var text by rememberSaveable(item.id) { mutableStateOf(item.rawText) }
    var remark by rememberSaveable(item.id) { mutableStateOf(item.remark.orEmpty()) }
    var useRaw by rememberSaveable(item.id) { mutableStateOf(item.useRawTextAsCopyTarget) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(StowShape.card),
        title = { Text("编辑内容与备注") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(StowSpacing.md)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("内容") },
                    minLines = 3,
                    maxLines = 6,
                    shape = StowShape.fieldShape,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                RemarkInputSection(
                    remark = remark,
                    onRemarkChange = { remark = it },
                    existingRemarks = existingRemarks
                )
                TextButton(
                    onClick = { useRaw = !useRaw },
                    modifier = Modifier.heightIn(min = StowSpacing.minTouch)
                ) {
                    Text(
                        if (useRaw) {
                            "当前按原文复制 · 点此改用自动提取"
                        } else {
                            "当前复制提取结果 · 点此改按原文"
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text, remark, useRaw) },
                enabled = text.isNotBlank() || item.imageFileName != null,
                shape = StowShape.fieldShape
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
