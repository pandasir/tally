package com.tally.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.tally.ui.components.ScreenHeader
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.theme.TallyColors
import kotlinx.coroutines.launch
import zed.rainxch.rikkaui.components.ui.badge.Badge
import zed.rainxch.rikkaui.components.ui.badge.BadgeSize
import zed.rainxch.rikkaui.components.ui.badge.BadgeVariant
import zed.rainxch.rikkaui.components.ui.button.Button
import zed.rainxch.rikkaui.components.ui.button.ButtonSize
import zed.rainxch.rikkaui.components.ui.button.ButtonVariant
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

@Composable
private fun SettingsSectionTitle(emoji: String, title: String) {
    val colors = RikkaTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.muted),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = emoji, variant = TextVariant.P, style = TextStyle(fontSize = 16.sp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            variant = TextVariant.P,
            color = colors.onBackground,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch { viewModel.importFrom(uri) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 122.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(title = "设置", subtitle = "备份与数据")
        }

        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionTitle("💾", "备份与恢复")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "每天首次打开自动备份一次，保留最近 7 份。备份是完整 JSON，恢复时会整体替换现有数据。",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        text = "备份并导出",
                        onClick = {
                            scope.launch {
                                val file = viewModel.exportNow()
                                runCatching {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        context.packageName + ".files",
                                        file,
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(intent, "导出备份到"),
                                    )
                                }
                            }
                        },
                        enabled = !state.busy,
                        variant = ButtonVariant.Default,
                        size = ButtonSize.Default,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        text = "从文件恢复",
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        enabled = !state.busy,
                        variant = ButtonVariant.Outline,
                        size = ButtonSize.Default,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (state.message != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.message.orEmpty(),
                        variant = TextVariant.Muted,
                        color = TallyColors.Positive,
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
            }
        }

        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionTitle("🗂", "最近的备份")
                Spacer(Modifier.height(8.dp))
                if (state.backups.isEmpty()) {
                    Text(
                        text = "还没有备份",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 13.sp),
                    )
                } else {
                    state.backups.forEachIndexed { index, item ->
                        if (index > 0) TallyDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.label,
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                style = TextStyle(fontSize = 14.sp),
                            )
                            Text(
                                text = item.sizeText,
                                variant = TextVariant.Muted,
                                style = TextStyle(fontSize = 12.sp),
                            )
                        }
                    }
                }
            }
        }

        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionTitle("✨", "关于")
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Tally 0.1.0",
                    variant = TextVariant.P,
                    color = colors.onBackground,
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "单设备 · 纯本地 · 无网络权限，账本只属于你。",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Badge(text = "复式记账", variant = BadgeVariant.Outline, size = BadgeSize.Sm)
                    Badge(text = "本地存储", variant = BadgeVariant.Outline, size = BadgeSize.Sm)
                    Badge(text = "JSON 备份", variant = BadgeVariant.Outline, size = BadgeSize.Sm)
                }
            }
        }
    }
}
