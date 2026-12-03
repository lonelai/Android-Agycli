package com.antigravity.client.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.client.data.ChatMessage
import com.antigravity.client.data.MessageRole
import com.antigravity.client.data.ThemeMode
import com.antigravity.client.ui.components.FloatingGlassTopBar

// 非连续曲率标准圆弧圆角矩形
private val BubbleShape = RoundedCornerShape(18.dp)
private val DockShape = RoundedCornerShape(20.dp)
private val ChipShape = RoundedCornerShape(12.dp)

@Composable
fun MainScreen(vm: AgentViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val isDark = when (state.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var promptText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 对话流底层（滚动内容会从上方模糊半透明圆形顶栏控件背后穿过）
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 96.dp,
                bottom = 176.dp,
                start = 14.dp,
                end = 14.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.statusBanner.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.refreshConnection() }
                    ) {
                        Text(
                            text = state.statusBanner!!,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            items(state.messages, key = { it.id }) { msg ->
                MessageCard(msg)
            }
        }

        // 悬浮模糊半透明圆形顶栏控件
        FloatingGlassTopBar(
            isDark = isDark,
            bridgeConnected = state.bridgeConnected,
            onOpenSessions = { vm.openSheet(ActiveSheet.SESSIONS) },
            onWakeTermux = {
                if (state.bridgeConnected) vm.refreshConnection() else vm.wakeTermuxBridge(context)
            },
            onOpenDiff = { vm.openSheet(ActiveSheet.DIFF) },
            onToggleTheme = { vm.toggleLightDark(isDark) },
            onOpenSettings = { vm.openSheet(ActiveSheet.SETTINGS) },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        // 底部非连续曲率圆角输入区 + 快捷参数栏
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 快捷状态芯片栏：模式 / 推理深度 / 模型 / @文件 / /命令 / !终端
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickParamChip(
                    label = "模式: ${state.executionMode.label}",
                    active = state.executionMode.cliValue != "default",
                    onClick = { vm.openSheet(ActiveSheet.MODE_MODEL) }
                )
                QuickParamChip(
                    label = "深度: ${state.effortLevel.label}",
                    active = false,
                    onClick = { vm.openSheet(ActiveSheet.MODE_MODEL) }
                )
                QuickParamChip(
                    label = state.selectedModel.ifEmpty { "默认模型" },
                    active = state.selectedModel.isNotEmpty(),
                    onClick = { vm.openSheet(ActiveSheet.MODE_MODEL) }
                )
                QuickParamChip(
                    label = if (state.shellPrefixMode) "! 终端模式" else "Agent 模式",
                    active = state.shellPrefixMode,
                    onClick = { vm.toggleShellPrefixMode() }
                )
            }

            // 已附加的 @file 芯片
            if (state.attachedFiles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.attachedFiles.forEach { filePath ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable { vm.removeAttachedFile(filePath) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "@${filePath.substringAfterLast('/')}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                }
            }

            // 主输入卡片（非连续曲率圆角矩形）
            Surface(
                shape = DockShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { vm.openSheet(ActiveSheet.FILES) }) {
                        Icon(
                            Icons.Rounded.AlternateEmail,
                            contentDescription = "引用文件 @",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { vm.openSheet(ActiveSheet.SLASH) }) {
                        Icon(
                            Icons.Rounded.Code,
                            contentDescription = "斜杠命令 /",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp, vertical = 8.dp)
                    ) {
                        if (promptText.isEmpty()) {
                            Text(
                                text = if (state.shellPrefixMode) "输入 Ubuntu 终端命令..." else "向 Antigravity 下达任务...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 15.sp
                            )
                        }
                        BasicTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 15.sp,
                                lineHeight = 20.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.width(4.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (state.isStreaming) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(40.dp)
                            .clickable {
                                if (state.isStreaming) {
                                    vm.cancelStreaming()
                                } else if (promptText.isNotBlank()) {
                                    vm.sendPrompt(promptText)
                                    promptText = ""
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isStreaming) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                                contentDescription = if (state.isStreaming) "停止" else "发送",
                                tint = if (state.isStreaming) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    AntigravitySheets(state = state, vm = vm)
}

@Composable
private fun QuickParamChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        shape = ChipShape,
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MessageCard(msg: ChatMessage) {
    val isUser = msg.role == MessageRole.USER
    val isSystem = msg.role == MessageRole.SYSTEM

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = BubbleShape,
            color = when {
                isUser -> MaterialTheme.colorScheme.primary
                isSystem -> MaterialTheme.colorScheme.surfaceVariant
                else -> MaterialTheme.colorScheme.surface
            },
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(if (isUser) 0.84f else 1f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (msg.isShell) Icons.Rounded.Terminal else Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                isSystem -> "System"
                                msg.isShell -> "Ubuntu Shell"
                                msg.isStreaming -> "Antigravity · 执行中..."
                                else -> "Antigravity"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (msg.toolLogs.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            msg.toolLogs.forEach { log ->
                                Text(
                                    text = log,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Text(
                    text = msg.content.ifEmpty { if (msg.isStreaming) "正在等待 agy 输出..." else "" },
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    fontFamily = if (msg.isShell) FontFamily.Monospace else FontFamily.Default,
                    fontSize = if (msg.isShell) 13.sp else 15.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}
