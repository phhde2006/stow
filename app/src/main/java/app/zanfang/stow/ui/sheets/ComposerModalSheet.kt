package app.zanfang.stow.ui.sheets

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.ui.ComposerDraftViewModel
import app.zanfang.stow.ui.components.StowComposerContent
import app.zanfang.stow.ui.components.StowSheetScaffold
import app.zanfang.stow.ui.theme.StowSpacing
import app.zanfang.stow.util.ClipboardHelper

/**
 * 新建暂放：草稿由 ViewModel 托管，旋转屏幕不丢暂存图。
 * 图片导入失败且已有文字时，只提供显式的「不存图片，只存文字」，绝不静默降级。
 */
@Composable
fun ComposerModalSheet(
    draftViewModel: ComposerDraftViewModel,
    defaultRetention: RetentionPolicy,
    isEncrypted: Boolean,
    existingRemarks: List<String>,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val draft by draftViewModel.state.collectAsState()

    LaunchedEffect(defaultRetention) {
        draftViewModel.applyDefaultRetentionIfUnset(defaultRetention)
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) draftViewModel.importImageUri(uri)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) draftViewModel.importImageUri(uri)
    }

    StowSheetScaffold(onDismiss = onDismiss, dragHandle = false) {
        StowComposerContent(
            title = if (isEncrypted) "新建加密暂放" else "新建暂放",
            text = draft.text,
            onTextChange = draftViewModel::updateText,
            retention = draft.retention,
            onRetentionChange = draftViewModel::updateRetention,
            useRawTextAsCopyTarget = draft.useRawTextAsCopyTarget,
            onUseRawTextChange = draftViewModel::updateUseRawText,
            stagedImageFile = draft.stagedImageFile,
            isImportingImage = draft.isImportingImage,
            isSaving = draft.isSaving,
            errorMessage = draft.errorMessage,
            showPasteButton = true,
            onPasteClick = {
                draftViewModel.appendPastedText(ClipboardHelper.readPlainText(context))
            },
            showPickImageButton = true,
            onPickImageClick = {
                try {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } catch (_: ActivityNotFoundException) {
                    openDocLauncher.launch(arrayOf("image/*"))
                }
            },
            onRemoveImageClick = draftViewModel::removeOrAbandonImage,
            onDismiss = onDismiss,
            onSaveClick = { draftViewModel.save(isEncrypted = isEncrypted, onSuccess = onSaved) },
            remark = draft.remark,
            onRemarkChange = draftViewModel::updateRemark,
            existingRemarks = existingRemarks,
            saveEnabledOverride = draft.canSave,
            retentionOptions = if (isEncrypted) {
                listOf(
                    RetentionPolicy.KEEP,
                    RetentionPolicy.HOURS_24,
                    RetentionPolicy.DAYS_3,
                    RetentionPolicy.DAYS_7
                )
            } else {
                RetentionPolicy.entries
            }
        )

        if (draft.imageImportFailed && draft.text.isNotBlank()) {
            TextButton(
                onClick = draftViewModel::removeOrAbandonImage,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 10.dp)
                    .heightIn(min = StowSpacing.minTouch)
            ) {
                Text("不存图片，只存文字")
            }
        }
    }
}
