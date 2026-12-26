package com.tally.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.domain.NetWorth
import com.tally.ui.theme.negativeColor
import zed.rainxch.rikkaui.components.ui.badge.Badge
import zed.rainxch.rikkaui.components.ui.badge.BadgeSize
import zed.rainxch.rikkaui.components.ui.badge.BadgeVariant
import zed.rainxch.rikkaui.components.ui.progress.Progress
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

/** 净资产主卡片：白底细边，大号黑色数字 + 一条资产占比进度。 */
@Composable
fun NetWorthCard(
    netWorth: NetWorth,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = RikkaTheme.colors

    FrostedCard(
        modifier = modifier,
        contentPadding = PaddingValues(18.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "净资产",
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
                modifier = Modifier.weight(1f),
            )
            Badge(
                text = if (onClick != null) "趋势 →" else "本地账本",
                variant = BadgeVariant.Outline,
                size = BadgeSize.Sm,
            )
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = money(netWorth.net),
            variant = TextVariant.H1,
            color = colors.onBackground,
            style = TextStyle(
                fontSize = 36.sp,
                lineHeight = 42.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.2).sp,
                fontFeatureSettings = "tnum",
            ),
        )

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            HeroStat(
                label = "总资产",
                value = money(netWorth.assets),
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(30.dp)
                    .background(colors.border),
            )
            Spacer(Modifier.width(16.dp))
            HeroStat(
                label = "总负债",
                value = money(netWorth.liabilities),
                valueColor = if (netWorth.liabilities > 0) negativeColor() else colors.onBackground,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(10.dp))

        val total = (netWorth.assets + netWorth.liabilities).coerceAtLeast(1L).toFloat()
        val assetRatio = (netWorth.assets / total).coerceIn(0f, 1f)
        Progress(
            progress = assetRatio,
            trackColor = colors.muted,
            fillColor = colors.primary,
            height = 5.dp,
        )
    }
}

@Composable
private fun HeroStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = RikkaTheme.colors.onBackground,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(RikkaTheme.colors.onMuted.copy(alpha = 0.5f)),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
            )
        }
        Text(
            text = value,
            variant = TextVariant.P,
            color = valueColor,
            style = TextStyle(
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
