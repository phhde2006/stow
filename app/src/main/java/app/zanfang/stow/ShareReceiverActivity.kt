package app.zanfang.stow

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.domain.RemarkOrganizer
import app.zanfang.stow.ui.ComposerDraftViewModel
import app.zanfang.stow.ui.components.StowComposerContent
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowTheme

/**
 * 独立系统分享接收页（Round 3 ViewModel 托管加固版）：
 * - 使用不透明柔和底色 + 底部 28dp 圆角面板，单层处理状态栏/挖孔/导航栏/IME 避让；
 * - ViewModel 托管草稿 ID 与图片导入状态，旋转屏幕不丢暂存图、不中断导入；
 * - 正文使用 getCharSequenceExtra；EXTRA_STREAM 与 ClipData 同 URI 去重，多图明确拒绝；
 * - 图片导入失败时禁止静默降级为纯文字保存，仅允许用户显式点击「放弃图片，仅存文字」。
 */
class ShareReceiverActivity : ComponentActivity() {

    private val draftViewModel: ComposerDraftViewModel by viewModels()

    private data class IncomingShare(
        val text: String,
        val imageUri: Uri?,
        val errorMessage: String?
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as StowApplication
        val incoming = parseIncomingIntent(intent)
        draftViewModel.initFromShareIfNeeded(
            initialText = incoming.text,
            imageUri = incoming.imageUri,
            initialError = incoming.errorMessage
        )

        setContent {
            StowTheme {
                val colors = LocalStowColors.current
                val haptic = LocalHapticFeedback.current
                val draft by draftViewModel.state.collectAsState()
                val snapshot by app.repository.snapshot.collectAsState()
                val defaultRetention by app.preferencesStore.defaultRetentionFlow
                    .collectAsState(initial = RetentionPolicy.HOURS_24)
                val existingRemarks = remember(snapshot.items) {
                    RemarkOrganizer.suggestRemarks(
                        snapshot.items.filter { !it.isEncrypted }
                    )
                }

                LaunchedEffect(Unit) {
                    app.repository.ensureInitialized()
                }
                LaunchedEffect(defaultRetention) {
                    draftViewModel.applyDefaultRetentionIfUnset(defaultRetention)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.canvasBackground)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = colors.cardSurface,
                        tonalElevation = 0.dp,
                        shadowElevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            StowComposerContent(
                                title = "存入暂放",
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
                                showPasteButton = false,
                                onPasteClick = {},
                                showPickImageButton = false,
                                onPickImageClick = {},
                                onRemoveImageClick = draftViewModel::removeOrAbandonImage,
                                onDismiss = { finish() },
                                onSaveClick = {
                                    draftViewModel.save {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        Toast.makeText(this@ShareReceiverActivity, "已存入暂放", Toast.LENGTH_SHORT).show()
                                        finish()
                                    }
                                },
                                remark = draft.remark,
                                onRemarkChange = draftViewModel::updateRemark,
                                existingRemarks = existingRemarks,
                                saveEnabledOverride = draft.canSave
                            )

                            // 图片失败且同时有文字时，提供显式“放弃图片，仅存文字”选项，绝不静默降级
                            if (draft.imageImportFailed && draft.text.isNotBlank()) {
                                TextButton(
                                    onClick = draftViewModel::removeOrAbandonImage,
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .padding(bottom = 10.dp)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("不存图片，只存文字")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun parseIncomingIntent(intent: Intent?): IncomingShare {
        if (intent == null || intent.action != Intent.ACTION_SEND) {
            return IncomingShare("", null, "一次只能存一段文字或一张图")
        }

        val subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()?.trim()
        val body = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()
        val sharedText = buildString {
            if (!subject.isNullOrEmpty() && (body.isNullOrEmpty() || !body.contains(subject))) {
                append(subject)
                if (!body.isNullOrEmpty()) append("\n")
            }
            if (!body.isNullOrEmpty()) {
                append(body)
            }
        }.trim()

        val uris = linkedSetOf<Uri>()
        val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        if (streamUri != null) {
            uris.add(streamUri)
        }

        val clipData = intent.clipData
        if (clipData != null) {
            for (i in 0 until clipData.itemCount) {
                val clipUri = clipData.getItemAt(i)?.uri
                if (clipUri != null) {
                    uris.add(clipUri)
                }
            }
        }

        if (uris.size > 1) {
            return IncomingShare(sharedText, null, "一次只能存一张图片")
        }

        val imageUri = uris.firstOrNull()
        val mime = intent.type.orEmpty()
        if (imageUri != null && imageUri.scheme != "content") {
            return IncomingShare(sharedText, null, "这张图没法直接读进来，请在应用里从相册选")
        }
        if (mime.startsWith("image/") && imageUri == null) {
            return IncomingShare(sharedText, null, "没读到分享的图片，重试一下或在应用里添加")
        }
        if (sharedText.isEmpty() && imageUri == null) {
            return IncomingShare("", null, "没读到可以保存的内容")
        }
        return IncomingShare(sharedText, imageUri, null)
    }
}
