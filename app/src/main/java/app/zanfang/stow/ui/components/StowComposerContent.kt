package app.zanfang.stow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.RetentionPolicy
import app.zanfang.stow.domain.SmartExtractor
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing
import java.io.File

/**
 * 主界面新建与系统分享接收共用的核心表单：
 * - 内容可滚动，底部「保存」键始终固定可达；
 * - 实时展示「将复制：…」并允许一键切换「按原文保存」；
 * - 触控热区均 >= 48dp。
 */
@Composable
fun StowComposerContent(
    title: String,
    text: String,
    onTextChange: (String) -> Unit,
    retention: RetentionPolicy,
    onRetentionChange: (RetentionPolicy) -> Unit,
    useRawTextAsCopyTarget: Boolean,
    onUseRawTextChange: (Boolean) -> Unit,
    stagedImageFile: File?,
    isImportingImage: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    showPasteButton: Boolean,
    onPasteClick: () -> Unit,
    showPickImageButton: Boolean,
    onPickImageClick: () -> Unit,
    onRemoveImageClick: () -> Unit,
    onDismiss: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
    remark: String = "",
    onRemarkChange: (String) -> Unit = {},
    existingRemarks: List<String> = emptyList(),
    saveEnabledOverride: Boolean? = null,
    retentionOptions: List<RetentionPolicy> = RetentionPolicy.entries
) {
    val colors = LocalStowColors.current
    val extraction = remember(text, stagedImageFile) {
        SmartExtractor.extract(text, hasImage = stagedImageFile != null)
    }
    val canSave = saveEnabledOverride
        ?: (!isSaving && !isImportingImage && (text.isNotBlank() || stagedImageFile != null))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // 顶栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "关闭",
                    tint = colors.textSecondary
                )
            }
        }

        // 中部可滚动内容区（保障小屏/横屏/大字模式下保存按钮始终可达）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = StowShape.mediumShape,
                    color = colors.dangerContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        color = colors.dangerTint,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                placeholder = {
                    Text(
                        text = "取件码、车位、链接，或者随便记一句…",
                        color = colors.textSecondary
                    )
                },
                minLines = 3,
                maxLines = 6,
                shape = StowShape.fieldShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = colors.borderStrong,
                    focusedContainerColor = colors.subtleSurface.copy(alpha = 0.45f),
                    unfocusedContainerColor = colors.subtleSurface.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // 主动粘贴 & 选图工具栏
            if (showPasteButton || showPickImageButton) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showPasteButton) {
                        OutlinedButton(
                            onClick = onPasteClick,
                            shape = StowShape.fieldShape,
                            border = BorderStroke(1.dp, colors.borderStrong),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("粘贴剪贴板")
                        }
                    }
                    if (showPickImageButton) {
                        OutlinedButton(
                            onClick = onPickImageClick,
                            enabled = !isImportingImage,
                            shape = StowShape.fieldShape,
                            border = BorderStroke(1.dp, colors.borderStrong),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (stagedImageFile != null) "更换图片" else "添加图片")
                        }
                    }
                }
            }

            // 图片导入中或已就绪预览
            if (isImportingImage) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.subtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "正在处理图片…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            } else if (stagedImageFile != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(StowShape.fieldShape)
                        .background(colors.subtleSurface)
                ) {
                    LocalImagePreview(
                        file = stagedImageFile,
                        contentDescription = "待保存图片预览",
                        maxEdgePx = 800,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Surface(
                        shape = StowShape.fullShape,
                        color = colors.cardSurface.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(48.dp)
                            .clickable(onClick = onRemoveImageClick)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "移除图片",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 识别预览条：清晰写出「将复制：…」，保留「按原文保存」
            val extractedPrimary = extraction.primaryValue
            if (!extractedPrimary.isNullOrBlank()) {
                val effectiveCopyPreview = if (useRawTextAsCopyTarget) text.trim() else extractedPrimary
                Surface(
                    shape = StowShape.mediumShape,
                    color = colors.subtleSurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (useRawTextAsCopyTarget) {
                                    "按原文复制"
                                } else {
                                    "识别为${extraction.kind.label}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            TextButton(
                                onClick = { onUseRawTextChange(!useRawTextAsCopyTarget) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = if (useRawTextAsCopyTarget) "只复制提取结果" else "改按原文",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                        Text(
                            text = "将复制：$effectiveCopyPreview",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 备注（选填）+ 当前分区已有备注快捷标签
            RemarkInputSection(
                remark = remark,
                onRemarkChange = onRemarkChange,
                existingRemarks = existingRemarks
            )

            // 保质期选择
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "保留时间",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    retentionOptions.forEach { policy ->
                        val selected = retention == policy
                        Surface(
                            shape = StowShape.mediumShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                colors.subtleSurface
                            },
                            border = if (selected) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable { onRetentionChange(policy) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = policy.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        colors.textPrimary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 底部主保存按钮（固定可达，>= 52dp）
        Button(
            onClick = onSaveClick,
            enabled = canSave,
            shape = StowShape.fieldShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("保存中…")
            } else {
                Text(
                    text = "保存",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
