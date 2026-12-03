package com.antigravity.client.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.client.data.EffortLevel
import com.antigravity.client.data.ExecutionMode
import com.antigravity.client.data.PermissionPreset
import com.antigravity.client.data.ThemeMode

private val SheetCorner = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private val CardCorner = RoundedCornerShape(16.dp)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AntigravitySheets(
    state: AgentUiState,
    vm: AgentViewModel
) {
    if (state.activeSheet == ActiveSheet.NONE) return

    ModalBottomSheet(
        onDismissRequest = { vm.closeSheet() },
        shape = SheetCorner,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        when (state.activeSheet) {
            ActiveSheet.SESSIONS -> SessionsSheetContent(state, vm)
            ActiveSheet.MODE_MODEL -> ModeModelSheetContent(state, vm)
            ActiveSheet.FILES -> FilesSheetContent(state, vm)
            ActiveSheet.SLASH -> SlashPaletteSheetContent(vm)
            ActiveSheet.DIFF -> DiffSheetContent(state, vm)
            ActiveSheet.SETTINGS -> SettingsPermissionsSheetContent(state, vm)
            ActiveSheet.NONE -> Unit
        }
    }
}

@Composable
private fun SessionsSheetContent(state: AgentUiState, vm: AgentViewModel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("会话管理 & 工作区", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Button(onClick = { vm.startNewSession() }, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("新会话")
            }
        }

        Surface(
            shape = CardCorner,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("当前工作目录 (--cwd)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(state.cwd, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                if (state.addDirs.isNotEmpty()) {
                    Text(
                        "附加目录 (--add-dir): ${state.addDirs.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.executeSlashCommand("/fork") }, shape = RoundedCornerShape(12.dp)) { Text("/fork 分支") }
            OutlinedButton(onClick = { vm.executeSlashCommand("/rewind") }, shape = RoundedCornerShape(12.dp)) { Text("/rewind 回退") }
            OutlinedButton(onClick = { vm.executeSlashCommand("/compact") }, shape = RoundedCornerShape(12.dp)) { Text("/compact 压缩") }
        }

        Text("历史会话 (/resume)", style = MaterialTheme.typography.labelLarge)
        if (state.sessions.isEmpty()) {
            Text("暂无本地桥接记录的会话。", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.sessions) { s ->
                    Surface(
                        shape = CardCorner,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.selectSession(s) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(s.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text(s.cwd, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModeModelSheetContent(state: AgentUiState, vm: AgentViewModel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("执行模式、模型与推理深度", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        Text("执行模式 (--mode)", style = MaterialTheme.typography.labelLarge)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ExecutionMode.entries.forEach { mode ->
                val selected = state.executionMode == mode
                Surface(
                    shape = CardCorner,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.setExecutionMode(mode) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, fontWeight = FontWeight.SemiBold)
                            Text(mode.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Text("推理深度 (--effort)", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EffortLevel.entries.forEach { eff ->
                FilterChip(
                    selected = state.effortLevel == eff,
                    onClick = { vm.setEffort(eff) },
                    label = { Text(eff.label) },
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("模型 (--model)", style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { vm.refreshModelsAndAgents() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "刷新模型")
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = state.selectedModel.isEmpty(),
                onClick = { vm.setModel("") },
                label = { Text("CLI 默认") },
                shape = RoundedCornerShape(12.dp)
            )
            state.availableModels.forEach { m ->
                FilterChip(
                    selected = state.selectedModel == m,
                    onClick = { vm.setModel(m) },
                    label = { Text(m) },
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        if (state.availableAgents.isNotEmpty()) {
            Text("子代理 (--agent)", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.selectedAgent.isEmpty(),
                    onClick = { vm.setAgent("") },
                    label = { Text("默认 Agent") },
                    shape = RoundedCornerShape(12.dp)
                )
                state.availableAgents.forEach { a ->
                    FilterChip(
                        selected = state.selectedAgent == a,
                        onClick = { vm.setAgent(a) },
                        label = { Text(a) },
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("终端沙盒 (--sandbox)", fontWeight = FontWeight.Medium)
                Text("限制命令仅在工作区与临时目录运行", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = state.sandboxEnabled, onCheckedChange = { vm.setSandbox(it) })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("跳过权限确认 (--dangerously-skip-permissions)", fontWeight = FontWeight.Medium)
                Text("高风险：自动批准所有编辑与命令", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Switch(checked = state.skipPermissions, onCheckedChange = { vm.setSkipPermissions(it) })
        }
    }
}

@Composable
private fun FilesSheetContent(state: AgentUiState, vm: AgentViewModel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("文件与目录 (@path / --add-dir)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (state.browseParent.isNotEmpty()) {
                OutlinedButton(onClick = { vm.loadFiles(state.browseParent) }, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("上级")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                state.browseDir,
                modifier = Modifier.weight(1f),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            OutlinedButton(onClick = { vm.setCwd(state.browseDir) }, shape = RoundedCornerShape(10.dp)) {
                Text("设为工作区", fontSize = 12.sp)
            }
            OutlinedButton(onClick = { vm.toggleAddDir(state.browseDir) }, shape = RoundedCornerShape(10.dp)) {
                Text(if (state.browseDir in state.addDirs) "移除附加" else "+附加目录", fontSize = 12.sp)
            }
        }

        LazyColumn(
            modifier = Modifier.heightIn(max = 340.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(state.files) { entry ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (entry.isDir) {
                                vm.loadFiles(entry.path)
                            } else {
                                vm.attachFile(entry.path)
                                vm.closeSheet()
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            if (entry.isDir) Icons.Rounded.Folder else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = if (entry.isDir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(entry.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (!entry.isDir) {
                            Text("@引用", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SlashPaletteSheetContent(vm: AgentViewModel) {
    var goalInput by remember { mutableStateOf("") }
    val commands = listOf(
        "/diff" to "查看变更 Diff",
        "/usage" to "查看额度与用量",
        "/mcp" to "MCP 服务器状态",
        "/compact" to "压缩上下文",
        "/rewind" to "回退对话历史",
        "/fork" to "分支当前会话",
        "/clear" to "清空并新开会话",
        "/statusline" to "状态栏信息",
        "/logout" to "退出登录凭据"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Antigravity 斜杠命令面板", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        Surface(shape = CardCorner, color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("自主目标模式 (/goal <objective>)", fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = { goalInput = it },
                        placeholder = { Text("输入自主完成的最终目标...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (goalInput.isNotBlank()) {
                                vm.executeSlashCommand("/goal ${goalInput.trim()}")
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            commands.forEach { (cmd, desc) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.clickable { vm.executeSlashCommand(cmd) }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(cmd, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiffSheetContent(state: AgentUiState, vm: AgentViewModel) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("工作区 Diff 变更视图 (/diff)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = { vm.loadDiff() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "刷新 Diff")
            }
        }

        val combined = buildString {
            if (state.diff.status.isNotBlank()) {
                appendLine("=== git status ===")
                appendLine(state.diff.status)
                appendLine()
            }
            if (state.diff.diff.isNotBlank()) {
                appendLine("=== Unstaged Diff ===")
                appendLine(state.diff.diff)
            }
            if (state.diff.staged.isNotBlank()) {
                appendLine("=== Staged Diff ===")
                appendLine(state.diff.staged)
            }
        }.ifBlank { state.diff.error.ifBlank { "当前工作区暂无未提交的代码变更。" } }

        Surface(
            shape = CardCorner,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 380.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                combined.lines().forEach { line ->
                    val lineColor = when {
                        line.startsWith("+") && !line.startsWith("+++") -> Color(0xFF16A34A)
                        line.startsWith("-") && !line.startsWith("---") -> Color(0xFFDC2626)
                        line.startsWith("@@") -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        text = line,
                        color = lineColor,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsPermissionsSheetContent(state: AgentUiState, vm: AgentViewModel) {
    val context = LocalContext.current
    var bridgeUrlInput by remember(state.bridgeUrl) { mutableStateOf(state.bridgeUrl) }
    var distroInput by remember(state.distroName) { mutableStateOf(state.distroName) }
    var newRuleText by remember { mutableStateOf("") }
    var ruleBucket by remember { mutableStateOf("allow") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("权限引擎 & CLI 设置 (/config)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        Text("明暗外观", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { tm ->
                FilterChip(
                    selected = state.themeMode == tm,
                    onClick = { vm.setThemeMode(tm) },
                    label = { Text(tm.label) },
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        Text("权限预设 (Deny > Ask > Allow)", style = MaterialTheme.typography.labelLarge)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PermissionPreset.entries.forEach { preset ->
                val selected = state.permissionPreset == preset
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.setPermissionPreset(preset) }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(preset.label, fontWeight = FontWeight.SemiBold)
                        Text(preset.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Text("细粒度权限规则 (如 command(git), file(/etc/*))", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("deny" to "Deny", "ask" to "Ask", "allow" to "Allow").forEach { (k, label) ->
                FilterChip(
                    selected = ruleBucket == k,
                    onClick = { ruleBucket = k },
                    label = { Text(label) },
                    shape = RoundedCornerShape(10.dp)
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newRuleText,
                onValueChange = { newRuleText = it },
                placeholder = { Text("action(target)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    vm.addPermissionRule(ruleBucket, newRuleText)
                    newRuleText = ""
                },
                shape = RoundedCornerShape(12.dp)
            ) { Text("添加") }
        }

        RuleChipsRow("Deny", state.denyRules) { vm.removePermissionRule("deny", it) }
        RuleChipsRow("Ask", state.askRules) { vm.removePermissionRule("ask", it) }
        RuleChipsRow("Allow", state.allowRules) { vm.removePermissionRule("allow", it) }

        HorizontalDivider()
        Text("本地 Ubuntu 桥接配置", style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(
            value = bridgeUrlInput,
            onValueChange = { bridgeUrlInput = it },
            label = { Text("Bridge URL") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = distroInput,
            onValueChange = { distroInput = it },
            label = { Text("proot-distro 发行版名称") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { vm.setBridgeConfig(bridgeUrlInput, distroInput) },
                shape = RoundedCornerShape(12.dp)
            ) { Text("保存并重连") }
            OutlinedButton(
                onClick = { vm.wakeTermuxBridge(context) },
                shape = RoundedCornerShape(12.dp)
            ) { Text("通过 Termux 唤醒") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleChipsRow(title: String, rules: List<String>, onRemove: (String) -> Unit) {
    if (rules.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rules.forEach { r ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { onRemove(r) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(r, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        Icon(Icons.Rounded.Close, contentDescription = "删除", modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}
