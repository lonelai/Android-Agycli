package com.antigravity.client.ui.screens

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.antigravity.client.data.AntigravityRepository
import com.antigravity.client.data.ChatMessage
import com.antigravity.client.data.ChatStreamRequest
import com.antigravity.client.data.DiffResponse
import com.antigravity.client.data.EffortLevel
import com.antigravity.client.data.ExecutionMode
import com.antigravity.client.data.FileEntry
import com.antigravity.client.data.MessageRole
import com.antigravity.client.data.PermissionPreset
import com.antigravity.client.data.SessionEntry
import com.antigravity.client.data.StreamEvent
import com.antigravity.client.data.TermuxLauncher
import com.antigravity.client.data.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.UUID

enum class ActiveSheet {
    NONE, SESSIONS, MODE_MODEL, FILES, SLASH, DIFF, SETTINGS
}

data class AgentUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val bridgeUrl: String = "http://127.0.0.1:18765",
    val distroName: String = "ubuntu",
    val bridgeConnected: Boolean = false,
    val agyVersion: String = "未连接",
    val cwd: String = "/root",
    val addDirs: List<String> = emptyList(),
    val executionMode: ExecutionMode = ExecutionMode.DEFAULT,
    val selectedModel: String = "",
    val availableModels: List<String> = emptyList(),
    val effortLevel: EffortLevel = EffortLevel.MEDIUM,
    val selectedAgent: String = "",
    val availableAgents: List<String> = emptyList(),
    val sandboxEnabled: Boolean = true,
    val skipPermissions: Boolean = false,
    val permissionPreset: PermissionPreset = PermissionPreset.DEFAULT,
    val allowRules: List<String> = emptyList(),
    val askRules: List<String> = emptyList(),
    val denyRules: List<String> = emptyList(),
    val verbosity: String = "normal",
    val conversationId: String = "",
    val continueLast: Boolean = false,
    val shellPrefixMode: Boolean = false,
    val attachedFiles: List<String> = emptyList(),
    val messages: List<ChatMessage> = listOf(
        ChatMessage(
            id = "welcome",
            role = MessageRole.SYSTEM,
            content = "Antigravity 本地图形客户端已就绪。\n点击左上角终端图标可检查或唤醒 Ubuntu 中的 agy 桥接服务，下方可一键切换模式、模型、推理深度与 / 命令。"
        )
    ),
    val sessions: List<SessionEntry> = emptyList(),
    val browseDir: String = "/root",
    val browseParent: String = "",
    val files: List<FileEntry> = emptyList(),
    val diff: DiffResponse = DiffResponse(),
    val activeSheet: ActiveSheet = ActiveSheet.NONE,
    val isStreaming: Boolean = false,
    val activeRunId: String = "",
    val statusBanner: String? = null
)

class AgentViewModel : ViewModel() {
    private val repo = AntigravityRepository()
    private val _state = MutableStateFlow(AgentUiState())
    val state: StateFlow<AgentUiState> = _state.asStateFlow()

    private var streamJob: Job? = null

    init {
        refreshConnection()
    }

    fun openSheet(sheet: ActiveSheet) {
        _state.update { it.copy(activeSheet = sheet) }
        when (sheet) {
            ActiveSheet.SESSIONS -> refreshSessions()
            ActiveSheet.FILES -> loadFiles(_state.value.browseDir.ifEmpty { _state.value.cwd })
            ActiveSheet.DIFF -> loadDiff()
            ActiveSheet.MODE_MODEL -> {
                refreshModelsAndAgents()
            }
            ActiveSheet.SETTINGS -> loadRemoteSettings()
            else -> Unit
        }
    }

    fun closeSheet() {
        _state.update { it.copy(activeSheet = ActiveSheet.NONE) }
    }

    fun toggleLightDark(currentlyDark: Boolean) {
        _state.update {
            it.copy(themeMode = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _state.update { it.copy(themeMode = mode) }
    }

    fun setBridgeConfig(url: String, distro: String) {
        _state.update { it.copy(bridgeUrl = url.trim(), distroName = distro.trim().ifEmpty { "ubuntu" }) }
        refreshConnection()
    }

    fun setExecutionMode(mode: ExecutionMode) {
        _state.update { it.copy(executionMode = mode) }
    }

    fun setModel(model: String) {
        _state.update { it.copy(selectedModel = model) }
    }

    fun setEffort(effort: EffortLevel) {
        _state.update { it.copy(effortLevel = effort) }
    }

    fun setAgent(agent: String) {
        _state.update { it.copy(selectedAgent = agent) }
    }

    fun setSandbox(enabled: Boolean) {
        _state.update { it.copy(sandboxEnabled = enabled) }
    }

    fun setSkipPermissions(enabled: Boolean) {
        _state.update { it.copy(skipPermissions = enabled) }
    }

    fun setPermissionPreset(preset: PermissionPreset) {
        _state.update {
            it.copy(
                permissionPreset = preset,
                sandboxEnabled = preset == PermissionPreset.DEFAULT || preset == PermissionPreset.AUTO,
                skipPermissions = preset == PermissionPreset.TURBO
            )
        }
        persistRemoteSettings()
    }

    fun addPermissionRule(bucket: String, rule: String) {
        val clean = rule.trim()
        if (clean.isEmpty()) return
        _state.update { st ->
            when (bucket) {
                "deny" -> st.copy(denyRules = (st.denyRules + clean).distinct())
                "ask" -> st.copy(askRules = (st.askRules + clean).distinct())
                else -> st.copy(allowRules = (st.allowRules + clean).distinct())
            }
        }
        persistRemoteSettings()
    }

    fun removePermissionRule(bucket: String, rule: String) {
        _state.update { st ->
            when (bucket) {
                "deny" -> st.copy(denyRules = st.denyRules - rule)
                "ask" -> st.copy(askRules = st.askRules - rule)
                else -> st.copy(allowRules = st.allowRules - rule)
            }
        }
        persistRemoteSettings()
    }

    fun setVerbosity(verbosity: String) {
        _state.update { it.copy(verbosity = verbosity) }
        persistRemoteSettings()
    }

    fun setCwd(dir: String) {
        _state.update { it.copy(cwd = dir, browseDir = dir) }
    }

    fun toggleAddDir(dir: String) {
        _state.update { st ->
            val updated = if (dir in st.addDirs) st.addDirs - dir else st.addDirs + dir
            st.copy(addDirs = updated)
        }
    }

    fun toggleShellPrefixMode() {
        _state.update { it.copy(shellPrefixMode = !it.shellPrefixMode) }
    }

    fun attachFile(path: String) {
        _state.update { st ->
            if (path in st.attachedFiles) st else st.copy(attachedFiles = st.attachedFiles + path)
        }
    }

    fun removeAttachedFile(path: String) {
        _state.update { st -> st.copy(attachedFiles = st.attachedFiles - path) }
    }

    fun wakeTermuxBridge(context: Context) {
        val res = TermuxLauncher.launchUbuntuBridge(context, _state.value.distroName)
        if (res.isSuccess) {
            _state.update { it.copy(statusBanner = "已向 Termux 发送唤醒指令，正在检测桥接服务...") }
            viewModelScope.launch {
                kotlinx.coroutines.delay(1800)
                refreshConnection()
            }
        } else {
            _state.update {
                it.copy(statusBanner = "无法自动唤醒 Termux：${res.exceptionOrNull()?.message ?: "请在 Termux 中运行 python3 ~/agy-bridge/agy_bridge.py"}")
            }
        }
    }

    fun refreshConnection() {
        viewModelScope.launch {
            val url = _state.value.bridgeUrl
            val res = repo.checkHealth(url)
            res.onSuccess { h ->
                _state.update {
                    it.copy(
                        bridgeConnected = h.ok,
                        agyVersion = if (h.agyAvailable) h.agyVersion.ifEmpty { "agy ready" } else "未检测到 agy",
                        cwd = if (it.cwd == "/root" && h.homeDir.isNotEmpty()) h.homeDir else it.cwd,
                        browseDir = if (it.browseDir == "/root" && h.homeDir.isNotEmpty()) h.homeDir else it.browseDir,
                        statusBanner = null
                    )
                }
                refreshModelsAndAgents()
                loadRemoteSettings()
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        bridgeConnected = false,
                        agyVersion = "桥接未启动",
                        statusBanner = "未连接到本地桥接 ($url)：${err.message ?: "请先在 Ubuntu 启动 agy_bridge.py"}"
                    )
                }
            }
        }
    }

    fun refreshModelsAndAgents() {
        viewModelScope.launch {
            val url = _state.value.bridgeUrl
            repo.getModels(url).onSuccess { r ->
                _state.update { it.copy(availableModels = r.models) }
            }
            repo.getAgents(url).onSuccess { r ->
                _state.update { it.copy(availableAgents = r.agents) }
            }
        }
    }

    fun refreshSessions() {
        viewModelScope.launch {
            repo.getSessions(_state.value.bridgeUrl).onSuccess { r ->
                _state.update { it.copy(sessions = r.sessions) }
            }
        }
    }

    fun selectSession(session: SessionEntry) {
        _state.update {
            it.copy(
                conversationId = session.id,
                cwd = session.cwd.ifEmpty { it.cwd },
                activeSheet = ActiveSheet.NONE,
                statusBanner = "已切换会话：${session.title}"
            )
        }
    }

    fun startNewSession() {
        _state.update {
            it.copy(
                conversationId = "",
                continueLast = false,
                messages = listOf(
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = MessageRole.SYSTEM,
                        content = "已开启新会话（/clear）。"
                    )
                ),
                activeSheet = ActiveSheet.NONE
            )
        }
    }

    fun loadFiles(dir: String) {
        viewModelScope.launch {
            repo.listFiles(_state.value.bridgeUrl, dir).onSuccess { r ->
                _state.update {
                    it.copy(browseDir = r.dir, browseParent = r.parent, files = r.entries)
                }
            }
        }
    }

    fun loadDiff() {
        viewModelScope.launch {
            repo.getDiff(_state.value.bridgeUrl, _state.value.cwd).onSuccess { d ->
                _state.update { it.copy(diff = d) }
            }
        }
    }

    fun loadRemoteSettings() {
        viewModelScope.launch {
            repo.getSettings(_state.value.bridgeUrl).onSuccess { env ->
                val obj = env.settings ?: return@onSuccess
                val perms = obj["permissions"]?.jsonObject
                val allow = perms?.get("allow")?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
                val ask = perms?.get("ask")?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
                val deny = perms?.get("deny")?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
                val modeStr = obj["agentMode"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val mode = ExecutionMode.entries.find { it.cliValue == modeStr } ?: _state.value.executionMode
                val presetStr = obj["permissionPreset"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val preset = PermissionPreset.entries.find { it.label == presetStr } ?: _state.value.permissionPreset
                val verb = obj["verbosity"]?.jsonPrimitive?.contentOrNull ?: _state.value.verbosity
                _state.update {
                    it.copy(
                        executionMode = mode,
                        permissionPreset = preset,
                        allowRules = allow,
                        askRules = ask,
                        denyRules = deny,
                        verbosity = verb
                    )
                }
            }
        }
    }

    fun persistRemoteSettings() {
        viewModelScope.launch {
            val st = _state.value
            val payload = buildJsonObject {
                put("agentMode", st.executionMode.cliValue)
                put("permissionPreset", st.permissionPreset.label)
                put("verbosity", st.verbosity)
                put("sandbox", st.sandboxEnabled)
                put("permissions", buildJsonObject {
                    put("allow", JsonArray(st.allowRules.map { JsonPrimitive(it) }))
                    put("ask", JsonArray(st.askRules.map { JsonPrimitive(it) }))
                    put("deny", JsonArray(st.denyRules.map { JsonPrimitive(it) }))
                })
            }
            repo.saveSettings(st.bridgeUrl, payload)
        }
    }

    fun executeSlashCommand(command: String) {
        val clean = command.trim()
        if (clean == "/clear") {
            startNewSession()
            return
        }
        if (clean == "/diff") {
            openSheet(ActiveSheet.DIFF)
            return
        }
        if (clean == "/resume") {
            openSheet(ActiveSheet.SESSIONS)
            return
        }
        if (clean == "/config" || clean == "/settings" || clean == "/permissions") {
            openSheet(ActiveSheet.SETTINGS)
            return
        }
        closeSheet()
        sendPrompt(clean, forceRaw = true)
    }

    fun sendPrompt(rawInput: String, forceRaw: Boolean = false) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || _state.value.isStreaming) return

        val st = _state.value
        val filePrefix = if (!forceRaw && st.attachedFiles.isNotEmpty()) {
            st.attachedFiles.joinToString(" ") { "@$it" } + "\n"
        } else ""
        val effectivePrompt = when {
            forceRaw -> trimmed
            st.shellPrefixMode && !trimmed.startsWith("!") -> "!$trimmed"
            else -> filePrefix + trimmed
        }

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = MessageRole.USER,
            content = effectivePrompt,
            isShell = effectivePrompt.startsWith("!")
        )
        val assistantId = UUID.randomUUID().toString()
        val assistantMsg = ChatMessage(
            id = assistantId,
            role = MessageRole.ASSISTANT,
            content = "",
            isStreaming = true,
            isShell = effectivePrompt.startsWith("!")
        )
        val runId = UUID.randomUUID().toString()

        _state.update {
            it.copy(
                messages = it.messages + userMsg + assistantMsg,
                attachedFiles = emptyList(),
                isStreaming = true,
                activeRunId = runId
            )
        }

        val request = ChatStreamRequest(
            prompt = effectivePrompt,
            cwd = st.cwd,
            mode = st.executionMode.cliValue,
            model = st.selectedModel,
            effort = st.effortLevel.cliValue,
            agent = st.selectedAgent,
            conversationId = st.conversationId,
            continueLast = st.continueLast,
            addDirs = st.addDirs,
            sandbox = st.sandboxEnabled,
            dangerouslySkipPermissions = st.skipPermissions,
            runId = runId
        )

        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            try {
                repo.streamChat(st.bridgeUrl, request).collect { event ->
                    when (event) {
                        is StreamEvent.Meta -> {
                            appendToolLog(assistantId, "CMD: ${event.command}")
                        }
                        is StreamEvent.Delta -> {
                            appendAssistantText(assistantId, event.text)
                        }
                        is StreamEvent.ToolInfo -> {
                            appendToolLog(assistantId, event.text)
                        }
                        is StreamEvent.Error -> {
                            appendAssistantText(assistantId, "\n[错误] ${event.message}")
                        }
                        is StreamEvent.Done -> {
                            finishStreaming(assistantId, event.conversationId)
                        }
                    }
                }
            } catch (e: Exception) {
                appendAssistantText(assistantId, "\n[连接中断] ${e.message ?: "无法连接到本地桥接服务"}")
                finishStreaming(assistantId, "")
            }
        }
    }

    fun cancelStreaming() {
        val runId = _state.value.activeRunId
        streamJob?.cancel()
        viewModelScope.launch {
            if (runId.isNotEmpty()) {
                repo.cancelRun(_state.value.bridgeUrl, runId)
            }
            _state.update { st ->
                st.copy(
                    isStreaming = false,
                    activeRunId = "",
                    messages = st.messages.map { m -> if (m.isStreaming) m.copy(isStreaming = false) else m }
                )
            }
        }
    }

    private fun appendAssistantText(id: String, delta: String) {
        _state.update { st ->
            st.copy(
                messages = st.messages.map { m ->
                    if (m.id == id) m.copy(content = m.content + delta) else m
                }
            )
        }
    }

    private fun appendToolLog(id: String, log: String) {
        _state.update { st ->
            st.copy(
                messages = st.messages.map { m ->
                    if (m.id == id) m.copy(toolLogs = (m.toolLogs + log).takeLast(12)) else m
                }
            )
        }
    }

    private fun finishStreaming(id: String, newConvId: String) {
        _state.update { st ->
            st.copy(
                isStreaming = false,
                activeRunId = "",
                conversationId = newConvId.ifEmpty { st.conversationId },
                messages = st.messages.map { m ->
                    if (m.id == id) {
                        m.copy(
                            isStreaming = false,
                            content = m.content.ifEmpty { "(命令执行完成，无文本输出)" }
                        )
                    } else m
                }
            )
        }
    }
}
