package app.zanfang.stow.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape

/**
 * 所有底部面板共用同一套外壳：28dp 顶圆角、拖拽条、导航栏与输入法避让。
 * 内容自己决定是否滚动与内边距。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StowSheetScaffold(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalStowColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = StowShape.sheetShape,
        containerColor = colors.cardSurface,
        dragHandle = if (dragHandle) {
            { BottomSheetDefaults.DragHandle(color = colors.borderStrong) }
        } else {
            null
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            content()
        }
    }
}
