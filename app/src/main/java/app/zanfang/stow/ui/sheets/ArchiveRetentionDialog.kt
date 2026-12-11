package app.zanfang.stow.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import app.zanfang.stow.data.ArchiveRetentionPolicy
import app.zanfang.stow.ui.components.StowSelectableRow
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing

@Composable
fun ArchiveRetentionDialog(
    archiveRetention: ArchiveRetentionPolicy,
    onSelect: (ArchiveRetentionPolicy) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalStowColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(StowShape.card),
        title = { Text("已收走回收时间") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(StowSpacing.sm)) {
                Text(
                    text = "到期或手动收走的条目超过该时间后，会自动彻底删除（包含附带图片）。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                ArchiveRetentionPolicy.entries.forEach { policy ->
                    StowSelectableRow(
                        label = if (policy == ArchiveRetentionPolicy.NEVER) {
                            policy.label
                        } else {
                            "满 ${policy.label}后自动彻底删除"
                        },
                        selected = archiveRetention == policy,
                        onClick = { onSelect(policy) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}
