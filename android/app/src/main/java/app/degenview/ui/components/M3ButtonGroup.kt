package app.degenview.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.degenview.ui.theme.DegenViewColors

data class ButtonGroupItem(
    val label: String? = null,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Material 3 Expressive Connected Button Group (Horizontal).
 * Outer corners are fully rounded (22.dp); inner corners are 4.dp and morph to 22.dp when selected.
 */
@Composable
fun M3ConnectedButtonGroupRow(
    items: List<ButtonGroupItem>,
    modifier: Modifier = Modifier,
    outerRadius: Dp = 20.dp,
    innerRadius: Dp = 4.dp,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { idx, item ->
            val isFirst = idx == 0
            val isLast = idx == items.lastIndex
            val startR by animateDpAsState(
                targetValue = if (isFirst || item.selected) outerRadius else innerRadius,
                label = "startR",
            )
            val endR by animateDpAsState(
                targetValue = if (isLast || item.selected) outerRadius else innerRadius,
                label = "endR",
            )
            val shape = RoundedCornerShape(
                topStart = startR,
                bottomStart = startR,
                topEnd = endR,
                bottomEnd = endR,
            )
            M3GroupSegment(item = item, shape = shape)
        }
    }
}

/**
 * Material 3 Expressive Connected Button Group (Vertical).
 */
@Composable
fun M3ConnectedButtonGroupColumn(
    items: List<ButtonGroupItem>,
    modifier: Modifier = Modifier,
    outerRadius: Dp = 20.dp,
    innerRadius: Dp = 4.dp,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items.forEachIndexed { idx, item ->
            val isFirst = idx == 0
            val isLast = idx == items.lastIndex
            val topR by animateDpAsState(
                targetValue = if (isFirst || item.selected) outerRadius else innerRadius,
                label = "topR",
            )
            val botR by animateDpAsState(
                targetValue = if (isLast || item.selected) outerRadius else innerRadius,
                label = "botR",
            )
            val shape = RoundedCornerShape(
                topStart = topR,
                topEnd = topR,
                bottomStart = botR,
                bottomEnd = botR,
            )
            M3GroupSegment(item = item, shape = shape)
        }
    }
}

@Composable
private fun M3GroupSegment(
    item: ButtonGroupItem,
    shape: RoundedCornerShape,
) {
    val bg by animateColorAsState(
        targetValue = if (item.selected) DegenViewColors.Accent else DegenViewColors.SurfaceVariant,
        label = "segBg",
    )
    val fg by animateColorAsState(
        targetValue = if (item.selected) DegenViewColors.OnAccent else DegenViewColors.TextPrimary,
        label = "segFg",
    )
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .clickable(onClick = item.onClick)
            .padding(
                horizontal = if (item.label != null) 11.dp else 9.dp,
                vertical = 7.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (item.icon != null) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = fg,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (item.label != null) {
                Text(
                    text = item.label,
                    color = fg,
                    fontSize = 11.sp,
                    fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}
