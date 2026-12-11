package app.zanfang.stow.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.zanfang.stow.ui.state.MainTab
import app.zanfang.stow.ui.theme.LocalStowColors
import app.zanfang.stow.ui.theme.StowMotion
import app.zanfang.stow.ui.theme.StowShape
import app.zanfang.stow.ui.theme.StowSpacing
import app.zanfang.stow.ui.theme.StowType
import app.zanfang.stow.ui.theme.motionEasing
import app.zanfang.stow.ui.theme.motionMillis

/**
 * 三个分区的切换器：选中项是滑动的白色 pill，而不是整块换色。
 * 计数单独用等宽小字，点选备注筛选不影响这里的数字。
 */
@Composable
fun SegmentedTabBar(
    selectedTab: MainTab,
    activeCount: Int,
    archiveCount: Int,
    vaultCount: Int?,
    isVaultUnlocked: Boolean,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current
    val tabs = listOf(MainTab.ACTIVE, MainTab.ARCHIVE, MainTab.VAULT)
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val animMillis = motionMillis(StowMotion.EMPHASIZED)
    val easing = motionEasing()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(StowShape.field))
            .background(colors.segmentedTrack)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(StowShape.field))
            .padding(4.dp)
    ) {
        val gap = 4.dp
        val itemWidth = (maxWidth - gap * 2) / 3
        val targetOffset = (itemWidth + gap) * selectedIndex
        val offsetX by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = tween(animMillis, easing = easing),
            label = "tabIndicator"
        )

        Surface(
            shape = RoundedCornerShape(StowShape.medium),
            color = colors.segmentedThumb,
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier
                .offset(x = offsetX)
                .width(itemWidth)
                .height(StowSpacing.minTouch)
        ) {}

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(StowSpacing.minTouch),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            TabItem(
                label = "待用",
                count = activeCount,
                showLockIcon = false,
                isVaultUnlocked = false,
                selected = selectedTab == MainTab.ACTIVE,
                onClick = { onSelect(MainTab.ACTIVE) },
                modifier = Modifier.weight(1f)
            )
            TabItem(
                label = "已收走",
                count = archiveCount,
                showLockIcon = false,
                isVaultUnlocked = false,
                selected = selectedTab == MainTab.ARCHIVE,
                onClick = { onSelect(MainTab.ARCHIVE) },
                modifier = Modifier.weight(1f)
            )
            TabItem(
                label = "加密区",
                count = vaultCount,
                showLockIcon = true,
                isVaultUnlocked = isVaultUnlocked,
                selected = selectedTab == MainTab.VAULT,
                onClick = { onSelect(MainTab.VAULT) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TabItem(
    label: String,
    count: Int?,
    showLockIcon: Boolean,
    isVaultUnlocked: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalStowColors.current
    val contentColor = if (selected) colors.textPrimary else colors.textSecondary

    Row(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(StowShape.medium))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (showLockIcon) {
            Icon(
                imageVector = if (isVaultUnlocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (count != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = count.toString(),
                style = StowType.meta,
                color = if (selected) colors.textSecondary else contentColor,
                maxLines = 1
            )
        }
    }
}
