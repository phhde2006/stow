package app.zanfang.stow.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.zanfang.stow.data.ItemKind
import app.zanfang.stow.data.StowItem
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowType
import java.io.File

/**
 * 卡片上的全部回调。整个列表共用同一个实例，
 * 避免父级重组时给每个条目重新生成一组 lambda。
 */
@Immutable
class ItemActions(
    val openDetail: (StowItem) -> Unit,
    val copy: (StowItem) -> Unit,
    val viewImage: (StowItem) -> Unit,
    val complete: (StowItem) -> Unit,
    val togglePin: (StowItem) -> Unit,
    val toggleWidgetShortcut: (StowItem) -> Unit,
    val changeRetention: (StowItem) -> Unit,
    val editText: (StowItem) -> Unit,
    val requestDelete: (StowItem) -> Unit,
    val restore: (StowItem) -> Unit = {},
    val openComposer: () -> Unit = {}
)

@Composable
fun KindPill(kind: ItemKind, modifier: Modifier = Modifier) {
    val colors = LocalStowColors.current
    val (background, foreground) = when (kind) {
        ItemKind.PICKUP_CODE -> colors.pickupContainer to colors.pickupTint
        ItemKind.PARKING -> colors.parkingContainer to colors.parkingTint
        ItemKind.LINK -> colors.linkContainer to colors.linkTint
        ItemKind.IMAGE -> colors.imageContainer to colors.imageTint
        ItemKind.NOTE -> colors.subtleSurface to colors.textSecondary
    }
    Surface(shape = StowShape.smallShape, color = background, modifier = modifier) {
        Text(
            text = kind.label,
            style = StowType.meta,
            color = foreground,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * 缩略图：圆角 = 卡片圆角 - 内缩距离，始终保持同心。
 * 图片本身再内缩 1dp，避免压在描边上。
 */
@Composable
fun ItemThumbnail(
    file: File?,
    size: Dp,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current
    val radius = StowShape.nested(StowShape.card, 6.dp)
    val shape = RoundedCornerShape(radius)

    Surface(
        shape = shape,
        color = colors.subtleSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .size(size)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(1.dp)
                .clip(RoundedCornerShape(radius - 1.dp))
        ) {
            LocalImagePreview(
                file = file,
                contentDescription = contentDescription,
                maxEdgePx = 420,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * 卡片主体文字：
 * - 取件码 / 车位用大号等宽数字；
 * - 链接显示标题与 URL；
 * - 其余按原文展示。
 */
@Composable
fun StowCardTextContent(
    item: StowItem,
    compactForThumbnail: Boolean
) {
    val colors = LocalStowColors.current
    val showPrimary = !item.useRawTextAsCopyTarget && !item.primaryValue.isNullOrBlank()

    when {
        showPrimary && (item.kind == ItemKind.PICKUP_CODE || item.kind == ItemKind.PARKING) -> {
            Text(
                text = item.primaryValue!!,
                style = StowType.numericAnchor(compact = compactForThumbnail),
                color = colors.textPrimary
            )
            if (!item.secondaryHint.isNullOrBlank()) {
                Text(
                    text = item.secondaryHint!!,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
            }
            if (item.rawText.isNotBlank() && item.rawText != item.primaryValue) {
                Text(
                    text = item.rawText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        showPrimary && item.kind == ItemKind.LINK -> {
            Text(
                text = item.secondaryHint ?: "网页链接",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.primaryValue!!,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.linkTint,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        else -> {
            if (item.rawText.isNotBlank()) {
                Text(
                    text = item.rawText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textPrimary,
                    maxLines = if (compactForThumbnail) 3 else 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 元信息行：12sp、次要色，不抢数字的注意力。 */
@Composable
fun MetaText(text: String, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color? = null) {
    Text(
        text = text,
        style = StowType.meta,
        color = color ?: LocalStowColors.current.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/** 供详情页复用的字段块。 */
@Composable
fun DetailField(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(bottom = 2.dp)) {
        Text(
            text = title,
            style = StowType.meta,
            color = LocalStowColors.current.textSecondary,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        content()
    }
}
