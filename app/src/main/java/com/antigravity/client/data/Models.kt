package com.antigravity.client.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色模式"),
    DARK("深色模式")
}

enum class ExecutionMode(val cliValue: String, val label: String, val summary: String) {
    DEFAULT("default", "Default", "修改文件与运行命令前均暂停确认"),
    AUTO("auto", "Auto", "沙盒内自动执行，外部命令智能评估"),
    ACCEPT_EDITS("accept-edits", "Accept Edits", "自动应用工作区编辑，终端命令仍需确认"),
    PLAN("plan", "Plan", "先只读分析并输出执行计划再修改")
}

enum class EffortLevel(val cliValue: String, val label: String) {
    LOW("low", "Low"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High"),
    XHIGH("xhigh", "XHigh"),
    MAX("max", "Max")
}

enum class PermissionPreset(val label: String, val summary: String) {
    REQUEST_REVIEW("Request Review", "无沙盒 · 所有命令与操作均询问"),
    DEFAULT("Default", "沙盒开启 · 沙盒内允许，外部询问"),
    AUTO("Auto", "沙盒开启 · 外部安全命令自动放行"),
    TURBO("Turbo", "无沙盒 · 全文件系统与命令直接放行")
}

enum class MessageRole { USER, ASSISTANT, SYSTEM }

data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
    val toolLogs: List<String> = emptyList(),
    val isStreaming: Boolean = false,
    val isShell: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class HealthResponse(
    val ok: Boolean = false,
    val bridgeVersion: String = "",
    val agyBin: String = "agy",
    val agyAvailable: Boolean = false,
    val agyVersion: String = "",
    val homeDir: String = "/root",
    val cwd: String = "/root"
)

@Serializable
data class ModelsResponse(
    val ok: Boolean = false,
    val models: List<String> = emptyList(),
    val raw: String = "",
    val error: String = ""
)

@Serializable
data class AgentsResponse(
    val ok: Boolean = false,
    val agents: List<String> = emptyList(),
    val raw: String = "",
    val error: String = ""
)

@Serializable
data class FileEntry(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val size: Long = 0
)

@Serializable
data class FilesResponse(
    val ok: Boolean = false,
    val dir: String = "",
    val parent: String = "",
    val entries: List<FileEntry> = emptyList(),
    val error: String = ""
)

@Serializable
data class DiffResponse(
    val ok: Boolean = false,
    val status: String = "",
    val diff: String = "",
    val staged: String = "",
    val error: String = ""
)

@Serializable
data class SessionEntry(
    val id: String,
    val title: String,
    val cwd: String = "",
    val updatedAt: Long = 0L
)

@Serializable
data class SessionsResponse(
    val ok: Boolean = false,
    val sessions: List<SessionEntry> = emptyList()
)

@Serializable
data class SettingsEnvelope(
    val ok: Boolean = false,
    val path: String = "",
    val settings: JsonObject? = null
)

@Serializable
data class SlashResponse(
    val ok: Boolean = false,
    val code: Int = 0,
    val stdout: String = "",
    val stderr: String = ""
)

@Serializable
data class ChatStreamRequest(
    val prompt: String,
    val cwd: String,
    val mode: String,
    val model: String,
    val effort: String,
    val agent: String,
    val conversationId: String,
    val continueLast: Boolean,
    val addDirs: List<String>,
    val sandbox: Boolean,
    val dangerouslySkipPermissions: Boolean,
    val runId: String
)

sealed class StreamEvent {
    data class Meta(val runId: String, val command: String) : StreamEvent()
    data class Delta(val text: String) : StreamEvent()
    data class ToolInfo(val text: String) : StreamEvent()
    data class Error(val message: String) : StreamEvent()
    data class Done(val code: Int, val conversationId: String) : StreamEvent()
}
