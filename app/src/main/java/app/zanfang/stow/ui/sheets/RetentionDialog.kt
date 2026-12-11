package app.zanfang.stow.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.ui.components.StowSelectableRow
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing

@Composable
fun RetentionDialog(
    item: StowItem,
    onSelect: (RetentionPolicy) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalStowColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(StowShape.card),
        title = { Text("保留时间") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(StowSpacing.sm)) {
                Text(
                    text = "改动会从现在重新开始计时。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                RetentionPolicy.entries.forEach { policy ->
                    StowSelectableRow(
                        label = policy.label,
                        selected = item.retention == policy,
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
