package app.zanfang.stow.ui.sheets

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
import androidx.compose.ui.text.style.TextOverflow
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing

/**
 * 只有「彻底删除」这类不可撤销的动作才弹确认；
 * 收走是可逆的，走 Snackbar 撤销。
 */
@Composable
fun ConfirmDeleteDialog(
    item: StowItem,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalStowColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(StowShape.card),
        title = { Text("彻底删除这条${item.kind.label}？") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(StowSpacing.sm)) {
                Text(
                    text = if (item.imageFileName != null) {
                        "删掉就找不回来了，里面的图片也会一起清掉。"
                    } else {
                        "删掉就找不回来了。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                if (item.copyableText() != null) {
                    Text(
                        text = item.copyableText()!!,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = StowShape.fieldShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("删除")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("保留") }
        }
    )
}
