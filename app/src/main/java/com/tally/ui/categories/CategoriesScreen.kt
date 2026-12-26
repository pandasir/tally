package com.tally.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.ui.components.CategoryBadge
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.categoryVisual
import com.tally.ui.theme.negativeColor
import zed.rainxch.rikkaui.components.ui.button.Button
import zed.rainxch.rikkaui.components.ui.button.ButtonSize
import zed.rainxch.rikkaui.components.ui.button.ButtonVariant
import zed.rainxch.rikkaui.components.ui.button.IconButton
import zed.rainxch.rikkaui.components.ui.dialog.Dialog
import zed.rainxch.rikkaui.components.ui.input.Input
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    var showAddDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<AccountEntity?>(null) }
    var showArchived by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onClose,
                variant = ButtonVariant.Ghost,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "分类管理",
                variant = TextVariant.H4,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
            IconButton(
                icon = Icons.Default.Add,
                contentDescription = "新增分类",
                onClick = { showAddDialog = true },
                variant = ButtonVariant.Outline,
            )
        }

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            DirectionSegmented(
                selected = state.direction,
                onSelect = viewModel::setDirection,
            )
        }

        if (state.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.error.orEmpty(),
                variant = TextVariant.Muted,
                color = negativeColor(),
                modifier = Modifier.padding(horizontal = 22.dp),
                style = TextStyle(fontSize = 12.sp),
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                TallyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                    state.active.forEachIndexed { index, category ->
                        if (index > 0) TallyDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryBadge(categoryVisual(category.name), size = 36.dp, emojiSize = 16.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = category.name,
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { renameTarget = category }
                                    .padding(vertical = 4.dp),
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                            )
                            IconButton(
                                icon = Icons.Default.KeyboardArrowUp,
                                contentDescription = "上移",
                                onClick = { viewModel.move(category.id, -1) },
                                enabled = index > 0 && !state.busy,
                                variant = ButtonVariant.Ghost,
                            )
                            IconButton(
                                icon = Icons.Default.KeyboardArrowDown,
                                contentDescription = "下移",
                                onClick = { viewModel.move(category.id, 1) },
                                enabled = index < state.active.lastIndex && !state.busy,
                                variant = ButtonVariant.Ghost,
                            )
                            Button(
                                text = "归档",
                                onClick = { viewModel.archive(category.id) },
                                enabled = !state.busy,
                                variant = ButtonVariant.Outline,
                                size = ButtonSize.Sm,
                            )
                        }
                    }
                }
            }

            if (state.archived.isNotEmpty()) {
                item {
                    TallyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showArchived = !showArchived }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "已归档分类（${state.archived.size}）",
                                variant = TextVariant.P,
                                color = colors.onMuted,
                                modifier = Modifier.weight(1f),
                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = if (showArchived) "收起 ▴" else "展开 ▾",
                                variant = TextVariant.Muted,
                                style = TextStyle(fontSize = 12.sp),
                            )
                        }
                        if (showArchived) {
                            Spacer(Modifier.height(6.dp))
                            state.archived.forEach { cat ->
                                TallyDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CategoryBadge(categoryVisual(cat.name), size = 34.dp, emojiSize = 15.sp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = cat.name,
                                        variant = TextVariant.P,
                                        color = colors.onBackground,
                                        modifier = Modifier.weight(1f),
                                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                    )
                                    Button(
                                        text = "恢复",
                                        onClick = { viewModel.restore(cat.id) },
                                        enabled = !state.busy,
                                        variant = ButtonVariant.Outline,
                                        size = ButtonSize.Sm,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val label = if (state.direction == AccountType.EXPENSE) "新增支出分类" else "新增收入分类"
        CategoryNameDialog(
            title = label,
            initial = "",
            confirmText = "添加",
            onDismiss = { showAddDialog = false },
            onConfirm = { name ->
                showAddDialog = false
                viewModel.addCategory(name)
            },
        )
    }

    renameTarget?.let { target ->
        CategoryNameDialog(
            title = "重命名分类",
            initial = target.name,
            confirmText = "保存",
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                viewModel.renameCategory(target, newName)
            },
        )
    }
}

@Composable
private fun DirectionSegmented(
    selected: AccountType,
    onSelect: (AccountType) -> Unit,
) {
    val colors = RikkaTheme.colors
    val items = listOf(AccountType.EXPENSE to "支出", AccountType.INCOME to "收入")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RikkaTheme.shapes.md)
            .background(colors.muted)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        items.forEach { (value, label) ->
            val active = selected == value
            val shape = RikkaTheme.shapes.sm
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .then(
                        if (active) {
                            Modifier.shadow(
                                elevation = 1.dp,
                                shape = shape,
                                ambientColor = Color.Black.copy(alpha = 0.08f),
                                spotColor = Color.Black.copy(alpha = 0.08f),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clip(shape)
                    .background(if (active) colors.background else Color.Transparent)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    variant = TextVariant.Small,
                    color = if (active) colors.onBackground else colors.onMuted,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

@Composable
private fun CategoryNameDialog(
    title: String,
    initial: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    Dialog(open = true, onDismiss = onDismiss, label = title) {
        Text(
            text = title,
            variant = TextVariant.H4,
            color = RikkaTheme.colors.onBackground,
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        )
        Spacer(Modifier.height(12.dp))
        Input(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "输入分类名称",
            clearable = true,
            onClear = { text = "" },
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                text = "取消",
                onClick = onDismiss,
                variant = ButtonVariant.Outline,
                size = ButtonSize.Default,
                modifier = Modifier.weight(1f),
            )
            Button(
                text = confirmText,
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank(),
                variant = ButtonVariant.Default,
                size = ButtonSize.Default,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
