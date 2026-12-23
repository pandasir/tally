package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.data.db.TxnKind
import com.tally.domain.formatMinor
import com.tally.ui.theme.TallyColors
import zed.rainxch.rikkaui.components.ui.separator.Separator
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

/** 白底细描边卡片 —— 对应 RikkaUI / shadcn 的 Card 视觉。 */
@Composable
fun TallyCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    shape: Shape = RikkaTheme.shapes.lg,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = RikkaTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** 旧名字兼容；新页面直接用 TallyCard。 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    TallyCard(modifier = modifier, content = content)
}

@Composable
fun TallyDivider(modifier: Modifier = Modifier) {
    Separator(modifier = modifier, color = RikkaTheme.colors.border.copy(alpha = 0.75f))
}

/** 页面标题：小号灰色副标题 + 大号黑色粗体标题 + 右侧操作区。 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
                )
            }
            Text(
                text = title,
                variant = TextVariant.H2,
                style = TextStyle(
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                ),
            )
        }
        trailing()
    }
}

/** 列表分组标题。 */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            variant = TextVariant.H4,
            modifier = Modifier.weight(1f),
            style = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        )
        trailing()
    }
}

/** 分类 / 账户标识：中性浅灰圆角方块 + emoji，让颜色只出现在金额和图表里。 */
@Composable
fun CategoryBadge(
    visual: Visual,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    emojiSize: TextUnit = 18.sp,
) {
    val shape = RoundedCornerShape(if (size >= 44.dp) 13.dp else 11.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(RikkaTheme.colors.muted),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = visual.emoji,
            color = RikkaTheme.colors.onBackground,
            style = TextStyle(fontSize = emojiSize, lineHeight = emojiSize * 1.2f),
        )
    }
}

@Composable
fun TxnListItem(
    row: TxnRow,
    modifier: Modifier = Modifier,
    showTime: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val colors = RikkaTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(visual = categoryVisual(row.title), size = 40.dp, emojiSize = 17.sp)
        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text = row.title,
                variant = TextVariant.P,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = buildString {
                    append(row.subtitle)
                    if (showTime) {
                        if (isNotEmpty()) append(" · ")
                        append(row.timeLabel)
                    }
                },
                variant = TextVariant.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Text(
            text = row.amountText,
            variant = TextVariant.P,
            color = when (row.kind) {
                TxnKind.INCOME -> TallyColors.Positive
                TxnKind.EXPENSE -> colors.onBackground
                else -> colors.onMuted
            },
            style = TextStyle(
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Composable
fun LabelValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = RikkaTheme.colors.onSurface,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, variant = TextVariant.Muted, style = TextStyle(fontSize = 12.sp))
        Text(
            text = value,
            variant = TextVariant.P,
            color = valueColor,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

fun money(minor: Long): String = "¥ " + formatMinor(minor)
